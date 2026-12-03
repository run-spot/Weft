package run.thespot.weft.gradle.analysis

/**
 * Reads one Kotlin file and reports the facts the Weft checks need: plugin declarations, `install`
 * calls with the literal configuration written inside them, `.get<T>()` lookups, and literal
 * `WeftHealthCheck(...)` declarations.
 *
 * The parser is deliberately structural rather than semantic: it follows Kotlin's bracket, comment,
 * and literal rules, but it does not resolve imports, type aliases, inheritance chains, or values
 * built at runtime. Anything it cannot read with certainty is left out instead of guessed, and the
 * checks that consume the model describe that limit in their messages.
 */
internal class WeftSourceParser(private val file: KotlinSourceFile) {
    private val clean: String = file.clean
    private val text: String = file.text

    fun parse(): ParsedFile {
        val installs = parseInstalls()
        val packageName = parsePackageName()
        val imports = parseImports()
        return ParsedFile(
            packageName = packageName,
            declarations = parseDeclarations(),
            installs = installs.map { it.site },
            lookups = parseLookups(),
            healthChecks = parseHealthChecks(),
            secretIssues = parseSecrets() + parseForbiddenKoinProperties() +
                installs.flatMap { it.forbiddenProperties },
            functions = parseFunctions(packageName),
            imports = imports,
            typeAliases = parseTypeAliases(packageName),
            declaredTypes = parseDeclaredTypes(packageName),
            koinDefinitions = parseKoinDefinitions(),
            pluginLookups = parsePluginLookups(),
        )
    }

    private fun parsePackageName(): String = packageRegex.find(clean)?.groupValues?.get(1).orEmpty()

    private fun parseImports(): List<SourceImport> = importRegex.findAll(clean).map { match ->
        val rawName = match.groupValues[1]
        val isWildcard = rawName.endsWith(".*")
        SourceImport(
            qualifiedName = rawName.removeSuffix(".*"),
            alias = match.groupValues[2].ifBlank { null },
            isWildcard = isWildcard,
        )
    }.toList()

    private fun parseTypeAliases(packageName: String): List<SourceTypeAlias> =
        typeAliasRegex.findAll(clean).map { match ->
            SourceTypeAlias(
                name = match.groupValues[1],
                target = match.groupValues[2],
                packageName = packageName,
                location = file.locationAt(match.range.first),
            )
        }.toList()

    private fun parseDeclaredTypes(packageName: String): List<SourceDeclaredType> =
        declaredTypeRegex.findAll(clean).map { match ->
            SourceDeclaredType(name = match.groupValues[1], packageName = packageName)
        }.toList()

    /**
     * Finds all source function declarations, including non-composable functions. The analyzer
     * needs the complete name set so an unqualified preview call cannot guess across overloads.
     */
    private fun parseFunctions(packageName: String): List<FunctionDeclaration> {
        val ownerRanges = parseOwnerRanges()
        val drafts = mutableListOf<FunctionDraft>()

        for (match in functionKeywordRegex.findAll(clean)) {
            val keywordEnd = match.range.last + 1
            val parametersOpen = findFunctionParametersOpen(keywordEnd) ?: continue
            val header = clean.substring(keywordEnd, parametersOpen)
            val name = parseFunctionName(header)?.first ?: continue
            val parametersClose = SourceText.findMatching(clean, parametersOpen, '(', ')') ?: continue
            val body = findFunctionBody(parametersClose + 1) ?: FunctionBody.none
            val prefix = parseFunctionPrefix(match.range.first)
            val owners = ownerRanges
                .filter { match.range.first > it.bodyOpen && match.range.first < it.bodyClose }
                .sortedBy { it.bodyOpen }
                .map { it.name }
            drafts += FunctionDraft(
                name = name,
                declarationStart = match.range.first,
                declarationEnd = when {
                    !body.hasBody -> parametersClose + 1
                    body.isBlock -> body.end + 1
                    else -> body.end
                },
                location = file.locationAt(match.range.first),
                packageName = packageName,
                ownerPath = owners,
                isConcrete = body.hasBody && "abstract" !in prefix.modifiers && "expect" !in prefix.modifiers,
                isSuppressed = prefix.annotations.any { annotation ->
                    annotation.name == "Suppress" &&
                        annotation.arguments?.let { KotlinStringLiterals.decode(it.trim())?.value } ==
                        WEFT_PREVIEW_SUPPRESSION &&
                        hasAdjacentSuppressionReason(annotation.start)
                },
                annotations = prefix.annotations.map { annotation ->
                    FunctionAnnotation(
                        name = annotation.name,
                        location = file.locationAt(annotation.start),
                    )
                },
                body = body,
            )
        }

        return drafts.map { draft ->
            val calls = if (draft.body.hasBody) {
                val nestedDeclarationRanges = drafts
                    .asSequence()
                    .filter { it.declarationStart >= draft.body.start && it.declarationStart < draft.body.end }
                    .map { it.declarationStart until it.declarationEnd }
                    .toList()
                parseCalls(draft.body.start, draft.body.end, nestedDeclarationRanges)
            } else {
                emptyList()
            }
            FunctionDeclaration(
                name = draft.name,
                location = draft.location,
                packageName = draft.packageName,
                ownerPath = draft.ownerPath,
                isConcrete = draft.isConcrete,
                isSuppressed = draft.isSuppressed,
                annotations = draft.annotations,
                calls = calls,
            )
        }
    }

    private fun parseOwnerRanges(): List<OwnerRange> {
        val owners = mutableListOf<OwnerRange>()
        val companionMatches = companionObjectRegex.findAll(clean).toList()
        val companionOffsets = companionMatches.mapTo(hashSetOf()) { match ->
            clean.indexOf("object", match.range.first)
        }

        for (match in declarationRegex.findAll(clean)) {
            if (match.groupValues[1] == "object" && match.range.first in companionOffsets) continue
            val bodyOpen = findOwnerBodyOpen(match.range.last + 1) ?: continue
            val bodyClose = SourceText.findMatching(clean, bodyOpen, '{', '}') ?: continue
            owners += OwnerRange(name = match.groupValues[2], bodyOpen = bodyOpen, bodyClose = bodyClose)
        }

        for (match in companionMatches) {
            val bodyOpen = findOwnerBodyOpen(match.range.last + 1) ?: continue
            val bodyClose = SourceText.findMatching(clean, bodyOpen, '{', '}') ?: continue
            val name = match.groupValues[1].ifBlank { "Companion" }
            owners += OwnerRange(name = name, bodyOpen = bodyOpen, bodyClose = bodyClose)
        }

        for (match in anonymousObjectRegex.findAll(clean)) {
            if (match.range.first in companionOffsets) continue
            val bodyOpen = findOwnerBodyOpen(match.range.last + 1) ?: continue
            val bodyClose = SourceText.findMatching(clean, bodyOpen, '{', '}') ?: continue
            owners += OwnerRange(name = "<anonymous object>", bodyOpen = bodyOpen, bodyClose = bodyClose)
        }

        return owners
    }

    private fun findOwnerBodyOpen(start: Int): Int? {
        var angleDepth = 0
        var parenDepth = 0
        var bracketDepth = 0
        var index = start
        while (index < clean.length) {
            when (val character = clean[index]) {
                '<' -> angleDepth++
                '>' -> angleDepth = (angleDepth - 1).coerceAtLeast(0)
                '(' -> parenDepth++
                ')' -> parenDepth = (parenDepth - 1).coerceAtLeast(0)
                '[' -> bracketDepth++
                ']' -> bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                '{' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) return index
                ';' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) return null
                '\n' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) {
                    val next = skipBlanks(index + 1)
                    if (startsNewDeclaration(next)) return null
                }
            }
            index++
        }
        return null
    }

    private fun findFunctionParametersOpen(start: Int): Int? {
        var index = skipBlanks(start)
        if (clean.startsWith("interface", index) && isWordEnd(index + "interface".length)) return null

        var angleDepth = 0
        var bracketDepth = 0
        while (index < clean.length) {
            when (val character = clean[index]) {
                '<' -> angleDepth++
                '>' -> angleDepth = (angleDepth - 1).coerceAtLeast(0)
                '[' -> bracketDepth++
                ']' -> bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                '(' -> if (angleDepth == 0 && bracketDepth == 0) return index
                '{', '=', ';' -> if (angleDepth == 0 && bracketDepth == 0) return null
                '\n' -> if (angleDepth == 0 && bracketDepth == 0) {
                    val next = skipBlanks(index + 1)
                    if (startsNewDeclaration(next)) return null
                }
            }
            index++
        }
        return null
    }

    private fun isWordEnd(offset: Int): Boolean =
        offset >= clean.length || !(clean[offset].isLetterOrDigit() || clean[offset] == '_')

    private fun parseFunctionName(header: String): Pair<String, Int>? {
        var end = header.length
        while (end > 0 && header[end - 1].isWhitespace()) end--
        if (end == 0) return null

        // Drop an optional function type-parameter list after the name, as in `fun card<T>(...)`.
        if (header[end - 1] == '>') {
            val open = findMatchingAngleBackward(header, end - 1) ?: return null
            end = open
            while (end > 0 && header[end - 1].isWhitespace()) end--
        }

        var nameStart = end
        while (nameStart > 0 && (header[nameStart - 1].isLetterOrDigit() || header[nameStart - 1] == '_')) {
            nameStart--
        }
        if (nameStart == end) return null
        val name = header.substring(nameStart, end)
        if (!identifierRegex.matches(name)) return null
        return name to nameStart
    }

    private fun findFunctionBody(start: Int): FunctionBody? {
        var angleDepth = 0
        var parenDepth = 0
        var bracketDepth = 0
        var index = start
        while (index < clean.length) {
            when (val character = clean[index]) {
                '<' -> angleDepth++
                '>' -> angleDepth = (angleDepth - 1).coerceAtLeast(0)
                '(' -> parenDepth++
                ')' -> parenDepth = (parenDepth - 1).coerceAtLeast(0)
                '[' -> bracketDepth++
                ']' -> bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                '{' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) {
                    val close = SourceText.findMatching(clean, index, '{', '}') ?: return null
                    return FunctionBody(start = index + 1, end = close, hasBody = true, isBlock = true)
                }

                '=' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) {
                    val expressionStart = index + 1
                    return FunctionBody(
                        start = expressionStart,
                        end = findExpressionBodyEnd(expressionStart),
                        hasBody = true,
                        isBlock = false,
                    )
                }

                ';', '}' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) return null
                '\n' -> if (angleDepth == 0 && parenDepth == 0 && bracketDepth == 0) {
                    val next = skipBlanks(index + 1)
                    if (next >= clean.length || startsNewDeclaration(next)) return null
                }
            }
            index++
        }
        return null
    }

    private fun findExpressionBodyEnd(start: Int): Int {
        var parenDepth = 0
        var bracketDepth = 0
        var braceDepth = 0
        var hasExpressionToken = false
        var index = start
        while (index < clean.length) {
            when (clean[index]) {
                '(' -> parenDepth++
                ')' -> parenDepth = (parenDepth - 1).coerceAtLeast(0)
                '[' -> bracketDepth++
                ']' -> bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                '{' -> braceDepth++
                '}' -> if (braceDepth > 0) braceDepth-- else return index
                ';' -> if (parenDepth == 0 && bracketDepth == 0 && braceDepth == 0) {
                    return index
                }

                '\n' -> if (parenDepth == 0 && bracketDepth == 0 && braceDepth == 0) {
                    val next = skipBlanks(index + 1)
                    if (
                        startsNewDeclaration(next) ||
                        (hasExpressionToken && startsSiblingStatement(next, start, index))
                    ) {
                        return index
                    }
                }
            }
            if (!clean[index].isWhitespace()) hasExpressionToken = true
            index++
        }
        return clean.length
    }

    /**
     * Detects statements that can follow an expression-bodied local function in its enclosing block.
     * Continuation operators and an unfinished multiline `if` condition remain part of the expression.
     */
    private fun startsSiblingStatement(from: Int, expressionStart: Int, lineEnd: Int): Boolean {
        if (from >= clean.length) return false
        if (isPendingIfCondition(expressionStart, lineEnd)) return false
        if (lineContinuesExpression(lineEnd)) return false

        val word = identifierRegex.find(clean, from)?.takeIf { it.range.first == from }?.value
        if (word in siblingStatementKeywords) return true

        val parenthesizedCall = callRegex.find(clean, from)?.takeIf { it.range.first == from }
        if (parenthesizedCall != null && parenthesizedCall.groupValues[1] !in nonCallKeywords) return true

        val trailingLambdaCall = trailingLambdaCallRegex.find(clean, from)?.takeIf { it.range.first == from }
        if (
            trailingLambdaCall != null &&
            trailingLambdaCall.groupValues[1] !in nonCallKeywords &&
            !isTrailingLambdaDeclarationOrTypeReference(from)
        ) {
            return true
        }

        val qualifiedCall = qualifiedCallRegex.find(clean, from)?.takeIf { it.range.first == from }
        if (qualifiedCall != null && qualifiedCall.groupValues[1] !in nonCallKeywords) return true

        val assignment = assignmentStartRegex.find(clean, from)?.takeIf { it.range.first == from }
        return assignment != null
    }

    private fun isPendingIfCondition(expressionStart: Int, lineEnd: Int): Boolean {
        val first = skipBlanks(expressionStart)
        val ifWord = identifierRegex.find(clean, first)?.takeIf { it.range.first == first } ?: return false
        if (ifWord.value != "if") return false
        val open = clean.indexOf('(', ifWord.range.last + 1).takeIf { it in (ifWord.range.last + 1) until lineEnd }
            ?: return false
        val close = SourceText.findMatching(clean, open, '(', ')') ?: return true
        return skipBlanks(close + 1) >= lineEnd
    }

    private fun lineContinuesExpression(lineEnd: Int): Boolean {
        var index = lineEnd - 1
        while (index >= 0 && clean[index].isWhitespace()) index--
        return clean.getOrNull(index) in expressionContinuationCharacters
    }

    private fun isTrailingLambdaDeclarationOrTypeReference(offset: Int): Boolean {
        if (previousNonWhitespaceCharacter(offset) == ':') return true
        return precedingIdentifier(offset) in typeDeclarationKeywords
    }

    private fun precedingIdentifier(offset: Int): String? {
        var end = offset
        while (end > 0 && clean[end - 1].isWhitespace()) end--
        var start = end
        while (start > 0 && (clean[start - 1].isLetterOrDigit() || clean[start - 1] == '_')) start--
        return clean.substring(start, end).takeIf { start < end }
    }

    private fun findMatchingAngleBackward(value: String, closeIndex: Int): Int? {
        var depth = 0
        var index = closeIndex
        while (index >= 0) {
            when (value[index]) {
                '>' -> depth++
                '<' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
            index--
        }
        return null
    }

    private fun parseFunctionPrefix(functionStart: Int): FunctionPrefix = parseDeclarationPrefix(
        functionStart,
        functionModifiers,
    )

    private fun parseDeclarationPrefix(start: Int, allowedModifiers: Set<String>): FunctionPrefix {
        val annotations = mutableListOf<ParsedAnnotation>()
        val modifiers = linkedSetOf<String>()
        var cursor = start

        while (cursor > 0) {
            cursor = skipWhitespaceBackward(cursor)
            if (cursor <= 0) break

            val annotation = parseAnnotationEndingAt(cursor)
            if (annotation != null) {
                annotations += annotation
                cursor = annotation.start
                continue
            }

            val word = trailingIdentifier(cursor) ?: break
            if (word.value !in allowedModifiers) break
            modifiers += word.value
            cursor = word.start
        }

        return FunctionPrefix(annotations = annotations.reversed(), modifiers = modifiers)
    }

    /**
     * Scans only structurally recognizable Koin Annotations definitions. Unresolved signatures and
     * source typealiases are deliberately omitted rather than inferred.
     */
    private fun parseKoinDefinitions(): List<KoinDefinition> {
        val definitions = mutableListOf<KoinDefinition>()
        val qualifierAnnotationTypes = Regex(
            """@(?:[A-Za-z_][A-Za-z0-9_]*\.)*Qualifier\s+annotation\s+class\s+([A-Za-z_][A-Za-z0-9_]*)""",
            RegexOption.IGNORE_CASE,
        ).findAll(clean).map { it.groupValues[1] }.toSet()

        for (match in functionKeywordRegex.findAll(clean)) {
            val paramsOpen = findFunctionParametersOpen(match.range.last + 1) ?: continue
            val header = clean.substring(match.range.last + 1, paramsOpen)
            val name = parseFunctionName(header)?.first ?: continue
            val paramsClose = SourceText.findMatching(clean, paramsOpen, '(', ')') ?: continue
            val prefix = parseFunctionPrefix(match.range.first)
            val annotations = prefix.annotations.filter { it.name.substringAfterLast('.') in koinDefinitionAnnotations }
            if (annotations.isEmpty()) continue
            val returnType = functionReturnType(paramsClose + 1) ?: continue
            definitions += KoinDefinition(
                name = name,
                kind = KoinDefinitionKind.FUNCTION,
                bindType = SourceText.simpleName(returnType),
                annotationNames = prefix.annotations.map { it.name.substringAfterLast('.') },
                qualifier = qualifier(prefix.annotations, qualifierAnnotationTypes),
                binds = parseBinds(prefix.annotations),
                supertypes = emptyList(),
                parameters = parseKoinParameters(paramsOpen + 1, paramsClose),
                location = file.locationAt(match.range.first),
            )
        }

        for (match in declarationRegex.findAll(clean)) {
            if (match.groupValues[1] != "class") continue
            val name = match.groupValues[2]
            val prefix = parseDeclarationPrefix(match.range.first, classModifiers)
            val annotations = prefix.annotations.filter { it.name.substringAfterLast('.') in koinDefinitionAnnotations }
            if (annotations.isEmpty()) continue
            val header = declarationHeader(match.range.last + 1) ?: continue
            val supers = splitTypeNames(header.supertypes)
            definitions += KoinDefinition(
                name = name,
                kind = KoinDefinitionKind.CLASS,
                bindType = name,
                annotationNames = prefix.annotations.map { it.name.substringAfterLast('.') },
                qualifier = qualifier(prefix.annotations, qualifierAnnotationTypes),
                binds = parseBinds(prefix.annotations),
                supertypes = supers,
                parameters = parseKoinParameters(header.parametersStart, header.parametersEnd),
                location = file.locationAt(match.range.first),
            )
        }
        return definitions.sortedWith(compareBy({ it.location.path }, { it.location.line }, { it.location.column }))
    }

    private fun functionReturnType(start: Int): String? {
        var index = skipBlanks(start)
        var colon = -1
        var angle = 0
        var paren = 0
        var bracket = 0
        while (index < clean.length) {
            when (clean[index]) {
                '<' -> angle++
                '>' -> angle = (angle - 1).coerceAtLeast(0)
                '(' -> paren++
                ')' -> paren = (paren - 1).coerceAtLeast(0)
                '[' -> bracket++
                ']' -> bracket = (bracket - 1).coerceAtLeast(0)
                ':' -> if (angle == 0 && paren == 0 && bracket == 0 && colon < 0) colon = index
                '=', '{', ';' -> if (angle == 0 && paren == 0 && bracket == 0) break
                '\n' -> if (angle == 0 && paren == 0 && bracket == 0 && colon < 0 &&
                    clean.substring(start, index).contains("where")
                ) break
            }
            if (angle == 0 && paren == 0 && bracket == 0 && clean.startsWith("where", index) &&
                isWordEnd(index + "where".length)
            ) break
            index++
        }
        if (colon < 0) return null
        val end = index
        return clean.substring(colon + 1, end).trim().takeIf { it.isNotEmpty() }
    }

    private fun parseKoinParameters(start: Int, end: Int): List<KoinParameter> =
        SourceText.splitTopLevel(clean, start, end).mapNotNull { span ->
            var value = clean.substring(span.start, span.end).trim()
            value = value.replace(Regex("\\b(vararg|val|var|noinline|crossinline)\\b"), " ").trim()
            val colon = topLevelCharacter(value, ':') ?: return@mapNotNull null
            val default = topLevelCharacter(value, '=')
            val type = value.substring(colon + 1, default ?: value.length).trim()
            if (type.isEmpty()) return@mapNotNull null
            val open = type.indexOf('<')
            val outer = SourceText.simpleName(if (open >= 0) type.substring(0, open) else type) ?: return@mapNotNull null
            val arguments = if (open >= 0) {
                val close = type.lastIndexOf('>')
                if (close <= open) emptyList() else SourceText.splitTopLevel(type, open + 1, close)
                    .mapNotNull { SourceText.simpleName(type.substring(it.start, it.end)) }
            } else emptyList()
            KoinParameter(outer, arguments)
        }

    private fun topLevelCharacter(value: String, target: Char): Int? {
        var depth = 0
        value.forEachIndexed { index, character ->
            when (character) {
                '<', '(', '[', '{' -> depth++
                '>', ')', ']', '}' -> depth--
                target -> if (depth == 0) return index
            }
        }
        return null
    }

    private fun qualifier(annotations: List<ParsedAnnotation>, declaredQualifiers: Set<String>): String? =
        annotations.firstNotNullOfOrNull { annotation ->
            val simple = annotation.name.substringAfterLast('.')
            when {
                simple == "Named" -> annotation.arguments?.let { namedArgumentRegex.find(it)?.let { m -> KotlinStringLiterals.decode(it.substring(m.range.last + 1).trim())?.value } }
                    ?: annotation.arguments?.trim()?.let { KotlinStringLiterals.decode(it)?.value }
                simple.endsWith("Qualifier", ignoreCase = true) || simple in declaredQualifiers -> simple
                else -> null
            }
        }

    private fun parseBinds(annotations: List<ParsedAnnotation>): List<String> = annotations.flatMap { annotation ->
        val args = annotation.arguments ?: return@flatMap emptyList()
        val match = Regex("\\bbinds\\s*=\\s*(\\[[^]]*]|arrayOf\\s*\\([^)]*\\))").find(args) ?: return@flatMap emptyList()
        Regex("([A-Za-z_][A-Za-z0-9_.]*)\\s*::\\s*class").findAll(match.groupValues[1])
            .mapNotNull { SourceText.simpleName(it.groupValues[1]) }.toList()
    }

    private fun splitTypeNames(supertypes: String): List<String> =
        SourceText.splitTopLevel(supertypes, 0, supertypes.length).mapNotNull { span ->
            SourceText.simpleName(supertypes.substring(span.start, span.end))
        }

    /** Matches only the class header and primary constructor; body text is not part of supertypes. */
    private fun declarationHeader(start: Int): DeclarationHeader? {
        var index = skipBlanks(start)
        if (index < clean.length && clean[index] == '<') {
            index = SourceText.findMatching(clean, index, '<', '>')?.plus(1) ?: return null
        }
        var paramsStart = -1
        var paramsEnd = -1
        if (index < clean.length && clean[index] == '(') {
            paramsStart = index + 1
            paramsEnd = SourceText.findMatching(clean, index, '(', ')') ?: return null
            index = paramsEnd + 1
        }
        var depth = 0
        var superStart = -1
        val headerEnd: Int
        while (index < clean.length) {
            when (clean[index]) {
                '(', '[', '<' -> depth++
                ')', ']', '>' -> depth--
                ':' -> if (depth == 0 && superStart < 0) superStart = index + 1
                '{', ';' -> if (depth == 0) break
                '\n' -> if (depth == 0 && startsNewDeclaration(index + 1)) break
            }
            index++
        }
        headerEnd = index
        val supers = if (superStart >= 0) clean.substring(superStart, headerEnd) else ""
        return DeclarationHeader(supers, paramsStart, paramsEnd)
    }

    /**
     * Finds direct class-token plugin resolutions. Generic `get<T>()`, value arguments, and other
     * unresolved call shapes are intentionally omitted.
     */
    private fun parsePluginLookups(): List<PluginLookupSite> = pluginLookupRegex.findAll(clean).mapNotNull { match ->
        val type = SourceText.simpleName(match.groupValues[2]) ?: return@mapNotNull null
        PluginLookupSite(
            type = type,
            receiver = receiverBefore(match.range.first),
            optional = match.groupValues[1] == "getOrNull",
            location = file.locationAt(match.range.first),
        )
    }.toList()

    private fun parseAnnotationEndingAt(end: Int): ParsedAnnotation? {
        var tokenEnd = end
        var argumentStart: Int? = null
        var argumentEnd: Int? = null

        if (tokenEnd > 0 && clean[tokenEnd - 1] == ')') {
            val open = findOpeningParenBackward(tokenEnd - 1) ?: return null
            argumentStart = open + 1
            argumentEnd = tokenEnd - 1
            tokenEnd = open
            while (tokenEnd > 0 && clean[tokenEnd - 1].isWhitespace()) tokenEnd--
        }

        var nameStart = tokenEnd
        while (nameStart > 0 && isAnnotationNameCharacter(clean[nameStart - 1])) nameStart--
        if (nameStart == tokenEnd || nameStart == 0 || clean[nameStart - 1] != '@') return null
        val name = clean.substring(nameStart, tokenEnd)
        val start = nameStart - 1
        val arguments = if (argumentStart != null && argumentEnd != null) {
            text.substring(argumentStart, argumentEnd)
        } else {
            null
        }
        return ParsedAnnotation(name = name, arguments = arguments, start = start)
    }

    private fun findOpeningParenBackward(closeIndex: Int): Int? {
        var depth = 0
        var index = closeIndex
        while (index >= 0) {
            when (clean[index]) {
                ')' -> depth++
                '(' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
            index--
        }
        return null
    }

    private fun isAnnotationNameCharacter(character: Char): Boolean =
        character.isLetterOrDigit() || character == '_' || character == '.' || character == ':'

    private fun skipWhitespaceBackward(start: Int): Int {
        var index = start
        while (index > 0 && clean[index - 1].isWhitespace()) index--
        return index
    }

    private fun trailingIdentifier(end: Int): TrailingIdentifier? {
        var start = end
        while (start > 0 && (clean[start - 1].isLetterOrDigit() || clean[start - 1] == '_')) start--
        if (start == end) return null
        return TrailingIdentifier(value = clean.substring(start, end), start = start)
    }

    private fun hasAdjacentSuppressionReason(suppressAnnotationStart: Int): Boolean {
        val lineStart = clean.lastIndexOf('\n', suppressAnnotationStart - 1) + 1
        if (lineStart <= 0) return false
        val previousLineEnd = lineStart - 1
        val previousLineStart = clean.lastIndexOf('\n', previousLineEnd - 1) + 1
        val previousLine = text.substring(previousLineStart, previousLineEnd).trimEnd('\r')
        val match = suppressionReasonRegex.matchEntire(previousLine) ?: return false
        return match.groupValues[1].trim().isNotEmpty()
    }

    private fun parseCalls(start: Int, end: Int, nestedDeclarationRanges: List<IntRange>): List<FunctionCallSite> {
        if (start >= end) return emptyList()
        val region = clean.substring(start, end)
        val parsedCalls = mutableListOf<ParsedCall>()
        callRegex.findAll(region).forEach { match ->
            parsedCalls += ParsedCall(name = match.groupValues[1], offset = start + match.range.first)
        }
        trailingLambdaCallRegex.findAll(region).forEach { match ->
            val offset = start + match.range.first
            if (isTrailingLambdaDeclarationOrTypeReference(offset)) return@forEach
            parsedCalls += ParsedCall(name = match.groupValues[1], offset = offset)
        }

        return parsedCalls.distinctBy { it.offset }.sortedBy { it.offset }.mapNotNull { call ->
            val name = call.name
            if (name in nonCallKeywords) return@mapNotNull null
            val offset = call.offset
            if (nestedDeclarationRanges.any { offset in it }) return@mapNotNull null
            val previous = previousNonWhitespaceCharacter(offset)
            if (previous == '@') return@mapNotNull null
            FunctionCallSite(
                name = name,
                isQualified = previous == '.' || previous == ':',
                location = file.locationAt(offset),
            )
        }.toList()
    }

    private fun previousNonWhitespaceCharacter(offset: Int): Char? {
        var index = offset - 1
        while (index >= 0 && clean[index].isWhitespace()) index--
        return clean.getOrNull(index)
    }

    private data class FunctionDraft(
        val name: String,
        val declarationStart: Int,
        val declarationEnd: Int,
        val location: SourceLocation,
        val packageName: String,
        val ownerPath: List<String>,
        val isConcrete: Boolean,
        val isSuppressed: Boolean,
        val annotations: List<FunctionAnnotation>,
        val body: FunctionBody,
    )

    private data class ParsedCall(
        val name: String,
        val offset: Int,
    )

    private data class FunctionBody(
        val start: Int,
        val end: Int,
        val hasBody: Boolean,
        val isBlock: Boolean,
    ) {
        companion object {
            val none = FunctionBody(start = 0, end = 0, hasBody = false, isBlock = false)
        }
    }

    private data class FunctionPrefix(
        val annotations: List<ParsedAnnotation>,
        val modifiers: Set<String>,
    )

    private data class ParsedAnnotation(
        val name: String,
        val arguments: String?,
        val start: Int,
    )

    private data class DeclarationHeader(
        val supertypes: String,
        val parametersStart: Int,
        val parametersEnd: Int,
    )

    private data class TrailingIdentifier(
        val value: String,
        val start: Int,
    )

    private data class OwnerRange(
        val name: String,
        val bodyOpen: Int,
        val bodyClose: Int,
    )

    // region Secrets

    /**
     * Scans the file as written for credentials that must not ship in an app.
     *
     * The raw text is scanned instead of the sanitized structure because secrets live inside string
     * literals and comments; blanking them would hide exactly what must be found. The model records
     * only the category and position, never the value.
     */
    private fun parseSecrets(): List<SecretIssue> = SecretRules.scan(file.path, text)

    /** Rejects privileged property names used by Koin annotations or client property maps. */
    private fun parseForbiddenKoinProperties(): List<SecretIssue> {
        val issues = mutableListOf<SecretIssue>()

        fun addIfForbidden(property: String?, offset: Int) {
            if (property == null || !SecretRules.isForbiddenClientProperty(property)) return
            issues += SecretIssue(
                rule = SecretRule.FORBIDDEN_CLIENT_PROPERTY,
                location = file.locationAt(offset),
                property = property,
            )
        }

        for (match in koinPropertyAnnotationRegex.findAll(clean)) {
            val open = clean.indexOf('(', match.range.first)
            val close = SourceText.findMatching(clean, open, '(', ')') ?: continue
            val argument = SourceText.splitTopLevel(clean, open + 1, close).firstOrNull() ?: continue
            val literalStart = skipBlanks(argument.start)
            val (literal, _) = readLiteralAt(literalStart) ?: continue
            addIfForbidden(literal.value, literalStart)
        }

        for (match in koinPropertiesRegex.findAll(clean)) {
            val propertiesOpen = clean.indexOf('(', match.range.first)
            val propertiesClose = SourceText.findMatching(clean, propertiesOpen, '(', ')') ?: continue
            val propertiesBody = clean.substring(propertiesOpen + 1, propertiesClose)
            val mapMatch = mapOfRegex.find(propertiesBody) ?: continue
            val mapOpen = propertiesOpen + 1 + propertiesBody.indexOf('(', mapMatch.range.first)
            val mapClose = SourceText.findMatching(clean, mapOpen, '(', ')') ?: continue

            for (entry in SourceText.splitTopLevel(clean, mapOpen + 1, mapClose)) {
                val entryText = clean.substring(entry.start, entry.end)
                val separator = topLevelToSeparator(entryText) ?: continue
                val keyEnd = entry.start + separator
                val property = literalValueAt(entry.start, keyEnd) ?: continue
                addIfForbidden(property, skipBlanks(entry.start))
            }
        }

        return issues
    }

    // endregion

    // region Declarations

    private fun parseDeclarations(): List<PluginDeclaration> {
        val declarations = mutableListOf<PluginDeclaration>()
        for (match in declarationRegex.findAll(clean)) {
            val name = match.groupValues[2]
            var index = skipBlanks(match.range.last + 1)
            if (index < clean.length && clean[index] == '<') {
                index = SourceText.findMatching(clean, index, '<', '>')?.plus(1) ?: continue
            }

            var depth = 0
            var supertypesStart = -1
            var bodyStart = -1
            var headerEnd = clean.length
            while (index < clean.length) {
                when (val character = clean[index]) {
                    '(', '[', '<' -> depth++
                    ')', ']', '>' -> depth--
                    else -> if (depth == 0) {
                        when (character) {
                            ':' -> if (supertypesStart < 0) supertypesStart = index + 1
                            '{' -> {
                                bodyStart = index
                                headerEnd = index
                            }

                            ';' -> headerEnd = index
                            '\n' -> if (supertypesStart >= 0 && startsNewDeclaration(index + 1)) {
                                headerEnd = index
                            }
                        }
                    }
                }
                if (headerEnd != clean.length) break
                index++
            }

            val supertypes = if (supertypesStart in 0 until headerEnd) {
                clean.substring(supertypesStart, headerEnd)
            } else {
                ""
            }
            val body = if (bodyStart >= 0) {
                val bodyEnd = SourceText.findMatching(clean, bodyStart, '{', '}') ?: clean.lastIndex
                clean.substring(bodyStart + 1, bodyEnd)
            } else {
                ""
            }

            val capabilityType = SourceText.weftPluginCapabilityType(supertypes)
                ?: SourceText.declaredPluginType(body)

            declarations += PluginDeclaration(
                name = name,
                capabilityType = capabilityType,
                location = file.locationAt(match.range.first),
            )
        }
        return declarations
    }

    // endregion

    // region install(...)

    private fun parseInstalls(): List<ParsedInstall> {
        val installs = mutableListOf<ParsedInstall>()
        for (match in installRegex.findAll(clean)) {
            val forbidden = mutableListOf<SecretIssue>()
            val open = clean.indexOf('(', match.range.first)
            val close = SourceText.findMatching(clean, open, '(', ')') ?: continue
            val arguments = SourceText.splitTopLevel(clean, open + 1, close)
            val firstArgument = arguments.firstOrNull()?.let { span ->
                clean.substring(span.start, span.end).trim()
            }.orEmpty()
            val symbol = SourceText.pluginSymbol(firstArgument) ?: continue

            var literals = emptyMap<String, StringLiteral>()
            var literalLocations = emptyMap<String, SourceLocation>()
            val blockStart = skipBlanks(close + 1)
            if (blockStart < clean.length && clean[blockStart] == '{') {
                val blockEnd = SourceText.findMatching(clean, blockStart, '{', '}') ?: clean.lastIndex
                val assignments = readAssignments(blockStart + 1, blockEnd)
                literals = assignments.literals.values.associate { it.property to it.literal }
                literalLocations = assignments.literals.values.associate { it.property to it.location }
                assignments.names.forEach { (property, offset) ->
                    if (!SecretRules.isForbiddenClientProperty(property)) return@forEach
                    forbidden += SecretIssue(
                        rule = SecretRule.FORBIDDEN_CLIENT_PROPERTY,
                        location = file.locationAt(offset),
                        property = property,
                    )
                }
            }

            installs += ParsedInstall(
                site = InstallSite(
                    symbol = symbol,
                    location = file.locationAt(match.range.first),
                    capabilityType = null,
                    literals = literals,
                    literalLocations = literalLocations,
                ),
                forbiddenProperties = forbidden,
            )
        }
        return installs
    }

    /**
     * Reads every `property = "literal"` assignment inside a configuration block.
     *
     * Only direct string literals are returned: a value read from a variable, a call, or another
     * literal kind cannot be checked from source, and reporting it as empty would be wrong.
     */
    private fun readAssignments(start: Int, end: Int): BlockAssignments {
        val literals = linkedMapOf<String, LiteralAssignment>()
        val names = mutableListOf<Pair<String, Int>>()
        val region = clean.substring(start, end)
        for (match in assignmentRegex.findAll(region)) {
            val property = match.groupValues[1]
            val offset = start + match.range.first
            names += property to offset
            val valueStart = skipBlanks(start + match.range.last + 1)
            if (valueStart >= end || clean[valueStart] != '"') continue
            val (literal, _) = readLiteralAt(valueStart) ?: continue
            literals.putIfAbsent(property, LiteralAssignment(property, literal, file.locationAt(offset)))
        }
        return BlockAssignments(literals = literals, names = names)
    }

    // endregion

    // region .get<T>()

    private fun parseLookups(): List<LookupSite> {
        val lookups = mutableListOf<LookupSite>()
        for (match in lookupRegex.findAll(clean)) {
            val open = clean.indexOf('<', match.range.first)
            val close = SourceText.findMatching(clean, open, '<', '>') ?: continue
            val type = SourceText.simpleName(clean.substring(open + 1, close)) ?: continue
            lookups += LookupSite(
                type = type,
                receiver = receiverBefore(match.range.first),
                location = file.locationAt(match.range.first),
            )
        }
        return lookups
    }

    /** The expression a `.get<T>()` call is called on, for example `LocalWeft.current`. */
    private fun receiverBefore(dotIndex: Int): String {
        var index = dotIndex - 1
        while (index >= 0 && (clean[index].isLetterOrDigit() || clean[index] == '_' || clean[index] == '.')) {
            index--
        }
        return clean.substring(index + 1, dotIndex).trim()
    }

    // endregion

    // region WeftHealthCheck(...)

    private fun parseHealthChecks(): List<DeclaredHealthCheck> {
        val checks = mutableListOf<DeclaredHealthCheck>()
        for (match in healthCheckRegex.findAll(clean)) {
            val open = clean.indexOf('(', match.range.first)
            val close = SourceText.findMatching(clean, open, '(', ')') ?: continue
            val check = readHealthCheck(match.range.first, open + 1, close) ?: continue
            checks += check
        }
        return checks
    }

    private fun readHealthCheck(declarationOffset: Int, start: Int, end: Int): DeclaredHealthCheck? {
        var name: String? = null
        var url: String? = null
        var method = "GET"
        var headers = emptyMap<String, String>()

        for (span in SourceText.splitTopLevel(clean, start, end)) {
            val argument = clean.substring(span.start, span.end)
            val named = namedArgumentRegex.find(argument) ?: continue
            val key = named.groupValues[1]
            val valueStart = span.start + named.range.last + 1
            when (key) {
                "name" -> name = literalValueAt(valueStart, span.end)
                "url" -> url = literalValueAt(valueStart, span.end)
                "method" -> method = literalValueAt(valueStart, span.end) ?: method
                "headers" -> headers = readMapLiterals(valueStart, span.end)
                else -> Unit
            }
        }

        val checkName = name ?: return null
        val checkUrl = url ?: return null
        return DeclaredHealthCheck(
            name = checkName,
            url = checkUrl,
            headers = headers,
            method = method,
            origin = "WeftHealthCheck declaration",
            location = file.locationAt(declarationOffset),
        )
    }

    /** Reads `mapOf("key" to "value", ...)` into a header map. */
    private fun readMapLiterals(start: Int, end: Int): Map<String, String> {
        val mapStart = clean.indexOf('(', start).takeIf { it in start until end } ?: return emptyMap()
        val mapEnd = SourceText.findMatching(clean, mapStart, '(', ')') ?: return emptyMap()
        val headers = linkedMapOf<String, String>()
        for (span in SourceText.splitTopLevel(clean, mapStart + 1, mapEnd)) {
            val entry = clean.substring(span.start, span.end)
            val separator = topLevelToSeparator(entry) ?: continue
            val key = literalValueAt(span.start, span.start + separator)
            val value = literalValueAt(span.start + separator + 4, span.end)
            if (key != null && value != null) headers[key] = value
        }
        return headers
    }

    private fun topLevelToSeparator(entry: String): Int? {
        var depth = 0
        var index = 0
        while (index < entry.length) {
            when (entry[index]) {
                '(', '[', '{', '<' -> depth++
                ')', ']', '}', '>' -> depth--
            }
            if (depth == 0 && entry.startsWith(" to ", index)) return index
            index++
        }
        return null
    }

    private fun literalValueAt(start: Int, end: Int): String? {
        val valueStart = skipBlanks(start)
        if (valueStart >= end) return null
        val (literal, _) = readLiteralAt(valueStart) ?: return null
        return literal.value.takeIf { !literal.hasInterpolation }
    }

    // endregion

    /** Reads the string literal beginning at [offset] and returns it with the offset just past it. */
    private fun readLiteralAt(offset: Int): Pair<StringLiteral, Int>? {
        if (offset >= text.length) return null
        if (text.startsWith("\"\"\"", offset)) {
            val end = text.indexOf("\"\"\"", startIndex = offset + 3)
            if (end < 0) return null
            val literal = KotlinStringLiterals.decode(text.substring(offset, end + 3)) ?: return null
            return literal to end + 3
        }
        if (text[offset] != '"') return null
        var index = offset + 1
        while (index < text.length) {
            when (text[index]) {
                '\\' -> index += 2
                '"' -> {
                    val literal = KotlinStringLiterals.decode(text.substring(offset, index + 1)) ?: return null
                    return literal to index + 1
                }

                '\n' -> return null
                else -> index++
            }
        }
        return null
    }

    /**
     * True when the line after [from] starts a new declaration, which ends a body-less supertype
     * list such as `interface Foo : Bar`. A supertype list may continue across lines, so a line
     * break alone does not end the header.
     */
    private fun startsNewDeclaration(from: Int): Boolean {
        var index = skipBlanks(from)
        while (index < clean.length) {
            val modifier = identifierRegex.find(clean, index)?.takeIf { it.range.first == index } ?: break
            if (modifier.value !in functionModifiers) break
            index = skipBlanks(modifier.range.last + 1)
        }
        return declarationStarters.any { clean.startsWith(it, index) }
    }

    private fun skipBlanks(start: Int): Int {
        var index = start
        while (index < clean.length && clean[index].isWhitespace()) index++
        return index
    }

    private companion object {
        const val WEFT_PREVIEW_SUPPRESSION = "WEFT_MISSING_COMPOSE_PREVIEW"
        val declarationRegex = Regex("""\b(class|object|interface)\s+([A-Za-z_][A-Za-z0-9_]*)""")
        val packageRegex = Regex("""(?m)^[ \t]*package\s+([A-Za-z_][A-Za-z0-9_.]*)""")
        val importRegex = Regex(
            """(?m)^[ \t]*import\s+([A-Za-z_][A-Za-z0-9_.]*(?:\.\*)?)(?:\s+as\s+([A-Za-z_][A-Za-z0-9_]*))?[ \t]*$""",
        )
        val typeAliasRegex = Regex(
            """\btypealias\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*([A-Za-z_][A-Za-z0-9_.]*)""",
        )
        val declaredTypeRegex = Regex(
            """\b(?:class|interface)\s+([A-Za-z_][A-Za-z0-9_]*)""",
        )
        val functionKeywordRegex = Regex("""\bfun\b""")
        val identifierRegex = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
        val callRegex = Regex("""(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_]*)\s*(?:<[^{}();]*>)?\s*\(""")
        val trailingLambdaCallRegex = Regex("""(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_]*)\s*(?:<[^{}();]*>)?\s*\{""")
        val qualifiedCallRegex = Regex(
            """(?:[A-Za-z_][A-Za-z0-9_]*\s*\.\s*)+([A-Za-z_][A-Za-z0-9_]*)\s*(?:<[^{}();]*>)?\s*(?:\(|\{)""",
        )
        val assignmentStartRegex = Regex("""([A-Za-z_][A-Za-z0-9_]*)\s*=(?!=|>)""")
        val suppressionReasonRegex = Regex("""[ \t]*//[ \t]*WEFT_MISSING_COMPOSE_PREVIEW:[ \t]*(.*?)[ \t]*$""")
        val companionObjectRegex = Regex("""\bcompanion\s+object(?:\s+([A-Za-z_][A-Za-z0-9_]*))?""")
        val anonymousObjectRegex = Regex("""\bobject\s*(?=[:{])""")
        val functionModifiers = setOf(
            "public", "private", "protected", "internal", "expect", "actual", "final", "open",
            "abstract", "override", "lateinit", "tailrec", "operator", "infix", "inline", "external",
            "suspend", "const", "data", "sealed", "annotation", "enum", "inner", "value", "companion",
        )
        val classModifiers = setOf(
            "data", "sealed", "value", "annotation", "enum", "inner", "companion", "expect", "actual",
            "open", "abstract", "public", "private", "internal", "protected", "suspend", "inline", "fun",
        )
        val koinDefinitionAnnotations = setOf("Single", "Factory", "KoinViewModel", "KoinWorker")
        val nonCallKeywords = setOf(
            "if", "for", "while", "when", "catch", "synchronized", "try", "finally", "else", "do",
            "return", "throw", "break", "continue", "object",
        )
        val typeDeclarationKeywords = setOf("class", "object", "interface")
        val siblingStatementKeywords = setOf("return", "throw", "if", "when", "try", "for", "while", "do", "break", "continue", "synchronized")
        val expressionContinuationCharacters = setOf('.', '?', '+', '-', '*', '/', '%', '&', '|', '=', '<', '>', ',', ':')
        val installRegex = Regex("""\binstall\s*\(""")
        val lookupRegex = Regex("""\.\s*get\s*<""")
        val pluginLookupRegex = Regex(
            """\.\s*(getOrNull|get)\s*\(\s*([A-Za-z_][A-Za-z0-9_.]*)\s*::\s*class\b""",
        )
        val healthCheckRegex = Regex("""\bWeftHealthCheck\s*\(""")
        val assignmentRegex = Regex("""([A-Za-z_][A-Za-z0-9_]*)\s*=""")
        val namedArgumentRegex = Regex("""^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=""")
        val koinPropertyAnnotationRegex =
            Regex("""@\s*(?:[A-Za-z_][A-Za-z0-9_]*\.)*(?:Property|PropertyValue)\s*\(""")
        val koinPropertiesRegex = Regex("""\bproperties\s*\(""")
        val mapOfRegex = Regex("""\bmapOf\s*\(""")
        val declarationStarters = listOf(
            "class ", "object ", "interface ", "fun ", "val ", "var ", "private ", "internal ",
            "public ", "protected ", "open ", "abstract ", "@", "import ", "package ", "enum ",
            "data ", "sealed ",
        )
    }
}

/** An `install(...)` call together with the forbidden properties its block assigns. */
internal data class ParsedInstall(
    val site: InstallSite,
    val forbiddenProperties: List<SecretIssue>,
)

/** A property written in a configuration block, whether or not its value is a literal. */
internal data class LiteralAssignment(
    val property: String,
    val literal: StringLiteral,
    val location: SourceLocation,
)

/** Every property name in a configuration block, plus the ones whose value is a readable literal. */
internal data class BlockAssignments(
    val literals: Map<String, LiteralAssignment>,
    val names: List<Pair<String, Int>>,
)

/** Offsets into a source string, with [end] exclusive. */
internal data class Span(val start: Int, val end: Int)

internal object SourceText {
    fun findMatching(text: String, openIndex: Int, open: Char, close: Char): Int? {
        var depth = 0
        var index = openIndex
        while (index < text.length) {
            when (text[index]) {
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return index
                }
            }
            index++
        }
        return null
    }

    /** Splits the arguments in `[start, end)` at top-level commas. */
    fun splitTopLevel(text: String, start: Int, end: Int): List<Span> {
        val spans = mutableListOf<Span>()
        var depth = 0
        var itemStart = start
        var index = start
        while (index < end) {
            when (text[index]) {
                '(', '[', '{', '<' -> depth++
                ')', ']', '}', '>' -> depth--
                ',' -> if (depth == 0) {
                    spans += Span(itemStart, index)
                    itemStart = index + 1
                }
            }
            index++
        }
        if (itemStart < end) spans += Span(itemStart, end)
        return spans.filter { text.substring(it.start, it.end).isNotBlank() }
    }

    /** Last identifier of a type reference such as `com.example.MapPlugin`. */
    fun simpleName(type: String): String? {
        var depth = 0
        val visible = StringBuilder()
        for (character in type.trim()) {
            when (character) {
                '<' -> depth++
                '>' -> depth--
                else -> if (depth == 0) visible.append(character)
            }
        }
        val name = visible.toString().substringAfterLast('.').trim()
        return name.takeIf { identifierRegex.matches(it) }
    }

    /** Plugin type from a supertype list, e.g. `WeftPlugin<MapConfig, MapPlugin>`. */
    fun weftPluginCapabilityType(supertypes: String): String? {
        val marker = weftPluginRegex.find(supertypes) ?: return null
        val open = supertypes.indexOf('<', marker.range.first)
        val close = findMatching(supertypes, open, '<', '>') ?: return null
        val arguments = splitTopLevel(supertypes, open + 1, close)
        return arguments.getOrNull(1)?.let { simpleName(supertypes.substring(it.start, it.end)) }
    }

    /** Plugin type from `override val type: KClass<X> = X::class` inside a declaration body. */
    fun declaredPluginType(body: String): String? {
        val assignment = typeAssignmentRegex.find(body)
        if (assignment != null) return simpleName(assignment.groupValues[1])
        val declaration = typeDeclarationRegex.find(body)
        return declaration?.let { simpleName(it.groupValues[1]) }
    }

    /** The class or object name installed by an `install(...)` call. */
    fun pluginSymbol(argument: String): String? {
        val trimmed = argument.trim()
        val name = trimmed.substringAfterLast('.')
        return name.takeIf { identifierRegex.matches(it) }
    }

    private val identifierRegex = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
    private val weftPluginRegex = Regex("""\bWeftPlugin\s*<""")
    private val typeAssignmentRegex =
        Regex("""\boverride\s+val\s+type\b[^\n=]*=\s*([A-Za-z_][A-Za-z0-9_.]*)\s*::\s*class""")
    private val typeDeclarationRegex = Regex("""\bval\s+type\s*:\s*KClass\s*<\s*([A-Za-z_][A-Za-z0-9_.]*)\s*>""")
}

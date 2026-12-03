package run.thespot.weft.webview.desktop.objc

import com.sun.jna.Callback
import com.sun.jna.Function
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import java.util.concurrent.ConcurrentHashMap

/**
 * A thin, allocation-conscious bridge to the Objective-C runtime.
 *
 * The Desktop engine does not ship a browser: it talks to the frameworks the operating system
 * already provides (`libobjc`, AppKit, WebKit). JNA is the only dependency, and it is used the way
 * the Tauri desktop shell uses the system web view — one process, the system's engine.
 *
 * Everything here must be called on the AWT event thread, which is the AppKit main thread on macOS.
 */
internal object Objc {

    private val runtime: ObjcRuntime = Native.load("objc", ObjcRuntime::class.java)

    /** Message sends are typed per signature because `objc_msgSend` is variadic in C. */
    private val send0: Send0 = Native.load("objc", Send0::class.java)
    private val sendPointer: SendPointer = Native.load("objc", SendPointer::class.java)
    private val send2: Send2 = Native.load("objc", Send2::class.java)
    private val send3: Send3 = Native.load("objc", Send3::class.java)
    private val send4: Send4 = Native.load("objc", Send4::class.java)
    private val sendBoolean: SendBoolean = Native.load("objc", SendBoolean::class.java)
    private val sendBoolean1: SendBoolean1 = Native.load("objc", SendBoolean1::class.java)
    private val sendDouble: SendDouble = Native.load("objc", SendDouble::class.java)
    private val sendLong: SendLong = Native.load("objc", SendLong::class.java)
    private val sendRect: SendRect = Native.load("objc", SendRect::class.java)

    private val selectorCache = ConcurrentHashMap<String, Pointer>()
    private val classCache = ConcurrentHashMap<String, Pointer>()
    private val retainedObjects = java.util.concurrent.CopyOnWriteArrayList<Pointer>()

    fun cls(name: String): Pointer? {
        classCache[name]?.let { return if (isNull(it)) null else it }
        val found = runtime.objc_getClass(name)
        if (isNull(found)) {
            classCache[name] = POINTER_NULL
            return null
        }
        classCache[name] = found!!
        return found
    }

    fun sel(name: String): Pointer {
        selectorCache[name]?.let { return it }
        val registered = runtime.sel_registerName(name)
        selectorCache[name] = registered
        return registered
    }

    fun str(value: String): Pointer {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val memory = Memory(bytes.size + 1L)
        memory.write(0, bytes, 0, bytes.size)
        memory.setByte(bytes.size.toLong(), 0)
        return sendPointer.objc_msgSend(cls("NSString")!!, sel("stringWithUTF8String:"), memory)
            ?: error("NSString could not be created")
    }

    fun string(pointer: Pointer?): String? {
        if (isNull(pointer)) return null
        val utf8 = send0.objc_msgSend(pointer!!, sel("UTF8String")) ?: return null
        if (isNull(utf8)) return null
        return utf8!!.getString(0, "UTF-8")
    }

    fun newObject(className: String): Pointer? {
        val clazz = cls(className) ?: return null
        return send0.objc_msgSend(clazz, sel("new"))
    }

    fun alloc(className: String): Pointer? {
        val clazz = cls(className) ?: return null
        return send0.objc_msgSend(clazz, sel("alloc"))
    }

    fun send(receiver: Pointer, selector: String): Pointer? =
        send0.objc_msgSend(receiver, sel(selector))

    fun send(receiver: Pointer, selector: String, argument: Pointer?): Pointer? =
        sendPointer.objc_msgSend(receiver, sel(selector), argument)

    fun send(receiver: Pointer, selector: String, first: Pointer?, second: Pointer?): Pointer? =
        send2.objc_msgSend(receiver, sel(selector), first, second)

    fun send(
        receiver: Pointer,
        selector: String,
        first: Pointer?,
        second: Pointer?,
        third: Pointer?,
    ): Pointer? = send3.objc_msgSend(receiver, sel(selector), first, second, third)

    fun send(
        receiver: Pointer,
        selector: String,
        first: Pointer?,
        second: Pointer?,
        third: Pointer?,
        fourth: Pointer?,
    ): Pointer? = send4.objc_msgSend(receiver, sel(selector), first, second, third, fourth)

    fun sendString(receiver: Pointer, selector: String, value: String): Pointer? =
        sendPointer.objc_msgSend(receiver, sel(selector), str(value))

    fun sendBoolean(receiver: Pointer, selector: String, value: Boolean): Unit =
        sendBoolean1.objc_msgSend(receiver, sel(selector), if (value) 1 else 0)

    fun sendBoolean(receiver: Pointer, selector: String, first: Pointer?, value: Boolean): Unit =
        send2.objc_msgSendBoolean(receiver, sel(selector), first, if (value) 1 else 0)

    fun boolean(receiver: Pointer, selector: String): Boolean =
        sendBoolean.objc_msgSend(receiver, sel(selector)).toInt() != 0

    fun long(receiver: Pointer, selector: String): Long = sendLong.objc_msgSend(receiver, sel(selector))

    fun setLong(receiver: Pointer, selector: String, value: Long) {
        sendLongSetter.objc_msgSend(receiver, sel(selector), value)
    }

    fun addObserver(target: Pointer, observer: Pointer, keyPath: String, options: Long) {
        sendObserverRegister.objc_msgSend(
            target,
            sel("addObserver:forKeyPath:options:context:"),
            observer,
            str(keyPath),
            options,
            null,
        )
    }

    fun removeObserver(target: Pointer, observer: Pointer, keyPath: String) {
        send2.objc_msgSend(target, sel("removeObserver:forKeyPath:"), observer, str(keyPath))
    }

    fun double(receiver: Pointer, selector: String): Double =
        sendDouble.objc_msgSend(receiver, sel(selector))

    fun sendRect(receiver: Pointer, selector: String, rect: NSRect) {
        sendRect.objc_msgSend(receiver, sel(selector), rect)
    }

    fun sendRect(receiver: Pointer, selector: String, rect: NSRect, argument: Pointer?): Pointer? =
        sendRectPointer.objc_msgSend(receiver, sel(selector), rect, argument)

    fun void(receiver: Pointer, selector: String) {
        send0.objc_msgSend(receiver, sel(selector))
    }

    fun void(receiver: Pointer, selector: String, argument: Pointer?) {
        sendPointer.objc_msgSendVoid(receiver, sel(selector), argument)
    }

    /** Loads a framework so its classes exist for [cls]. */
    fun loadFramework(name: String) {
        Native.load(name, Library::class.java)
    }

    fun arrayObjects(array: Pointer?): List<Pointer> {
        if (array == null || array == POINTER_NULL) return emptyList()
        val count = long(array, "count")
        return (0 until count).mapNotNull { index -> sendLongPointer.objc_msgSend(array, sel("objectAtIndex:"), index) }
    }

    fun dataBytes(data: Pointer?): ByteArray? {
        if (data == null || data == POINTER_NULL) return null
        val length = long(data, "length")
        if (length <= 0L) return ByteArray(0)
        val bytes = send0.objc_msgSend(data, sel("bytes")) ?: return null
        return bytes.getByteArray(0, length.toInt())
    }

    fun data(bytes: ByteArray): Pointer {
        val memory = Memory(bytes.size.toLong().coerceAtLeast(1L))
        if (bytes.isNotEmpty()) memory.write(0, bytes, 0, bytes.size)
        return dataWithBytes.objc_msgSend(cls("NSData")!!, sel("dataWithBytes:length:"), memory, bytes.size.toLong())
            ?: error("NSData allocation failed")
    }

    /**
     * Invokes an Objective-C block that the framework handed to a delegate callback.
     *
     * A block's layout on every 64-bit Apple ABI is `isa, flags, reserved, invoke, descriptor`,
     * so the callable entry point is the fifth word. The frameworks pass stack blocks that stay
     * valid for the duration of the callback, which is why every delegate here answers
     * synchronously.
     */
    @Suppress("UNCHECKED_CAST")
    fun invokeBlock(block: Pointer, returnType: Class<*>, vararg arguments: Any?) {
        val invoke = block.getPointer(BLOCK_INVOKE_OFFSET)
        val args = arguments.copyOf() as Array<Any?>
        Function.getFunction(invoke).invoke(returnType, args)
    }

    /** Copies a block handed to a delegate so it stays callable after the callback returns. */
    fun copyBlock(block: Pointer): Pointer? = blocks._Block_copy(block)

    fun releaseBlock(block: Pointer) {
        blocks._Block_release(block)
    }

    fun retain(pointer: Pointer?): Pointer? {
        if (isNull(pointer)) return null
        val kept = send0.objc_msgSend(pointer!!, sel("retain"))
        if (kept != null) retainedObjects += kept
        return kept
    }

    fun release(pointer: Pointer?) {
        if (isNull(pointer)) return
        retainedObjects.remove(pointer)
        void(pointer!!, "release")
    }

    // MARK: - Runtime class creation

    fun createClass(name: String, methods: List<ObjcMethod>): ObjcClass {
        val existing = cls(name)
        if (existing != null) return ObjcClass(name, existing, emptyList())
        val parent = cls("NSObject") ?: error("NSObject is unavailable")
        val clazz = runtime.objc_allocateClassPair(parent, name, 0L)
            ?: error("Objective-C class $name already exists")
        methods.forEach { method ->
            runtime.class_addMethod(clazz, sel(method.selector), method.implementation, method.types)
        }
        runtime.objc_registerClassPair(clazz)
        // The lookup above cached the miss; the class exists now.
        classCache.remove(name)
        return ObjcClass(name, clazz, methods.map { it.implementation })
    }

    class ObjcClass internal constructor(
        val name: String,
        val pointer: Pointer,
        internal val implementations: List<Callback>,
    ) {
        fun instantiate(): Pointer =
            send(pointer, "new") ?: error("could not instantiate $name")
    }

    data class ObjcMethod(
        val selector: String,
        val types: String,
        val implementation: Callback,
    )

    private const val BLOCK_INVOKE_OFFSET = 24L
    private val POINTER_NULL: Pointer = Pointer(0)

    private fun isNull(pointer: Pointer?): Boolean = pointer == null || Pointer.nativeValue(pointer) == 0L

    private interface ObjcRuntime : Library {
        fun objc_getClass(name: String): Pointer?
        fun sel_registerName(name: String): Pointer
        fun objc_allocateClassPair(parent: Pointer, name: String, extraBytes: Long): Pointer
        fun objc_registerClassPair(cls: Pointer)
        fun class_addMethod(cls: Pointer, name: Pointer, imp: Callback, types: String): Byte
    }

    private interface Send0 : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer): Pointer?
    }

    private interface SendPointer : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, argument: Pointer?): Pointer?

        fun objc_msgSendVoid(receiver: Pointer, selector: Pointer, argument: Pointer?)
    }

    private interface Send2 : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, first: Pointer?, second: Pointer?): Pointer?

        fun objc_msgSendBoolean(receiver: Pointer, selector: Pointer, first: Pointer?, second: Byte)
    }

    private interface Send3 : Library {
        fun objc_msgSend(
            receiver: Pointer,
            selector: Pointer,
            first: Pointer?,
            second: Pointer?,
            third: Pointer?,
        ): Pointer?
    }

    private interface Send4 : Library {
        fun objc_msgSend(
            receiver: Pointer,
            selector: Pointer,
            first: Pointer?,
            second: Pointer?,
            third: Pointer?,
            fourth: Pointer?,
        ): Pointer?
    }

    private interface SendBoolean : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer): Byte
    }

    private interface SendBoolean1 : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, value: Byte)
    }

    private interface SendDouble : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer): Double
    }

    private interface SendLong : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer): Long
    }

    private interface SendLongSetter : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, value: Long)
    }

    private val sendLongSetter: SendLongSetter = Native.load("objc", SendLongSetter::class.java)

    private interface SendObserverRegister : Library {
        fun objc_msgSend(
            receiver: Pointer,
            selector: Pointer,
            observer: Pointer,
            keyPath: Pointer,
            options: Long,
            context: Pointer?,
        )
    }

    private val sendObserverRegister: SendObserverRegister =
        Native.load("objc", SendObserverRegister::class.java)

    private interface SendLongPointer : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, index: Long): Pointer?
    }

    private val sendLongPointer: SendLongPointer = Native.load("objc", SendLongPointer::class.java)

    private interface DataWithBytes : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, bytes: Pointer, length: Long): Pointer?
    }

    private val dataWithBytes: DataWithBytes = Native.load("objc", DataWithBytes::class.java)

    private interface BlockRuntime : Library {
        fun _Block_copy(block: Pointer): Pointer?

        fun _Block_release(block: Pointer)
    }

    private val blocks: BlockRuntime = Native.load("System", BlockRuntime::class.java)

    private interface SendRect : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, rect: NSRect)
    }

    private interface SendRectPointer : Library {
        fun objc_msgSend(receiver: Pointer, selector: Pointer, rect: NSRect, argument: Pointer?): Pointer?
    }

    private val sendRectPointer: SendRectPointer = Native.load("objc", SendRectPointer::class.java)
}

/**
 * `NSRect` passed by value to `setFrame:`.
 *
 * Only the frame setter needs a struct; every geometry value the engine reads comes from AWT, which
 * reports the same points as AppKit.
 */
@Structure.FieldOrder("x", "y", "width", "height")
internal class NSRect() : Structure(), Structure.ByValue {
    @JvmField
    var x: Double = 0.0

    @JvmField
    var y: Double = 0.0

    @JvmField
    var width: Double = 0.0

    @JvmField
    var height: Double = 0.0

    constructor(x: Double, y: Double, width: Double, height: Double) : this() {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }
}

/** Holds the identifier a delegate class uses to find its screen. */
internal object ObjcHostRegistry {
    private val hosts = ConcurrentHashMap<Long, Any>()

    fun register(instance: Pointer, host: Any) {
        hosts[Pointer.nativeValue(instance)] = host
    }

    fun lookup(instance: Pointer): Any? = hosts[Pointer.nativeValue(instance)]

    fun unregister(instance: Pointer) {
        hosts.remove(Pointer.nativeValue(instance))
    }
}

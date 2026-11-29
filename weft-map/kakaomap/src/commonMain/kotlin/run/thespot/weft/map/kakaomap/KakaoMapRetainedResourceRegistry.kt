package run.thespot.weft.map.kakaomap

/** Retains native resources only while their keys appear in the committed map snapshot. */
internal class KakaoMapRetainedResourceRegistry<K : Any, V : Any>(
    private val create: (K) -> V,
    private val release: (V) -> Unit,
) {
    private val resources = mutableMapOf<K, V>()

    fun getOrCreate(key: K): V = resources.getOrPut(key) { create(key) }

    fun retainOnly(keys: Set<K>) {
        resources.keys.filterNot(keys::contains).forEach { key ->
            resources.remove(key)?.let(release)
        }
    }
}

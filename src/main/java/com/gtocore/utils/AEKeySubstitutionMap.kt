package com.gtocore.utils

import appeng.api.stacks.AEKey
import appeng.api.stacks.AEKeyObjectMap

class AEKeySubstitutionMap(priorityGroups: List<List<AEKey>>) {

    // 仅记录有替换规则的 Key -> 首选 Key；未命中的 Key 直接返回自身，避免无界缓存动态 NBT 物品。
    private val keyToPreferred: AEKeyObjectMap<AEKey, AEKey>

    init {
        val mapBuilder = AEKeyObjectMap<AEKey, AEKey>()
        priorityGroups.forEach { group ->
            if (group.isNotEmpty()) {
                val preferred = group.first()
                group.forEach { key ->
                    mapBuilder[key] = preferred
                }
            }
        }
        this.keyToPreferred = mapBuilder
    }

    /**
     * 获取给定AEKey的替换项（首选Key）。
     *
     * @param key 需要查询的原始AEKey。
     * @return 替换后的首选AEKey。如果该Key没有定义替换规则，则返回其自身。
     */
    fun getSubstitution(key: AEKey): AEKey {
        if (keyToPreferred.isEmpty()) return key
        return keyToPreferred[key] ?: key
    }

    companion object {
        @JvmField
        val EMPTY = AEKeySubstitutionMap(emptyList())
    }
}

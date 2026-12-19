package com.gtocore.utils

import com.gtocore.common.machine.multiblock.part.ae.MEPatternPartMachine

import appeng.api.networking.IGrid
import appeng.blockentity.crafting.PatternProviderBlockEntity
import appeng.parts.crafting.PatternProviderPart
import com.glodblock.github.extendedae.common.parts.PartExPatternProvider
import com.glodblock.github.extendedae.common.tileentities.TileExPatternProvider
import com.gtolib.api.ae2.IExpandedGrid

import java.lang.Runnable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object AEPatternRefresher {

    private const val TASK_CHUNK_SIZE = 15
    private const val DELAY_BETWEEN_CHUNKS_MS = 50L
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "GTO-AEPatternRefresher").apply { isDaemon = true }
    }

    @JvmStatic
    fun refresh(grid: IGrid) {
        // 1. 安全检查：确保我们在服务端且 Grid 有效
        val level = grid.pivot?.level ?: return
        val server = level.server

        // 2. [主线程] 收集所有任务
        // 必须在主线程收集，因为 getActiveMachines 不是线程安全的
        val refreshTasks = mutableListOf<Runnable>()

        // 收集标准样板提供者
        grid.getMachines(PatternProviderBlockEntity::class.java).forEach { machine ->
            refreshTasks.add(
                Runnable {
                    if (!machine.isRemoved) {
                        machine.logic.updatePatterns()
                    }
                },
            )
        }

        grid.getMachines(PatternProviderPart::class.java).forEach { machine ->
            refreshTasks.add(
                Runnable {
                    if (machine.mainNode.grid == grid) {
                        machine.logic.updatePatterns()
                    }
                },
            )
        }

        grid.getMachines(TileExPatternProvider::class.java).forEach { machine ->
            refreshTasks.add(
                Runnable {
                    if (!machine.isRemoved) {
                        machine.logic.updatePatterns()
                    }
                },
            )
        }

        grid.getMachines(PartExPatternProvider::class.java).forEach { machine ->
            refreshTasks.add(
                Runnable {
                    if (machine.mainNode.grid == grid) {
                        machine.logic.updatePatterns()
                    }
                },
            )
        }

        // 收集 GTOCore/GTCEu 扩展机器
        if (grid is IExpandedGrid) {
            grid.machines.values()
                .mapNotNull { it.owner as? MEPatternPartMachine<*> }
                .distinct()
                .forEach { machine ->
                    refreshTasks.add(
                        Runnable {
                            if (!machine.isRemoved && machine.grid == grid) {
                                machine.refreshPatterns()
                            }
                        },
                    )
                }
        }

        if (refreshTasks.isEmpty()) return

        refreshTasks.chunked(TASK_CHUNK_SIZE).forEachIndexed { idx, chunk ->
            scheduler.schedule(
                {
                    if (!server.isRunning) return@schedule
                    server.execute {
                        if (!server.isRunning) return@execute
                        chunk.forEach { task ->
                            try {
                                task.run()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }
                },
                idx * DELAY_BETWEEN_CHUNKS_MS,
                TimeUnit.MILLISECONDS,
            )
        }
    }
}

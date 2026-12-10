/**
 * Botania 流水线：`Botania/` 子仓作为独立 source set 编译，打成 `build/botania/botania-mod.jar`，
 * 运行任务把它放进各运行目录的 `mods`，由 Forge 作为独立模组加载。
 *
 * 这样植物魔法始终拥有自己的事件总线，主模组只在编译期引用它的类，不代管注册。
 */

val sourceSets = the<SourceSetContainer>()
val mainSourceSet = sourceSets["main"]
val botaniaVersion = property("botania_version").toString()
val botaniaOut: File = layout.buildDirectory.dir("botania").get().asFile
val modJar = botaniaOut.resolve("botania-mod.jar")

if (!file("Botania/src/main/java/vazkii").isDirectory) {
    throw GradleException("缺少 Botania 源码（Botania/ submodule）:\n  git submodule update --init Botania")
}

val botaniaSourceSet = sourceSets.create("botania") {
    java.srcDir("Botania/src/main/java")
    resources.srcDirs("Botania/src/main/resources", "Botania/src/generated/resources")
    // 只依赖主工程的依赖 jar，不依赖主工程输出：两边没有循环编译
    compileClasspath = configurations.getByName("compileClasspath")
}

logger.lifecycle("Botania pipeline: source set = ${botaniaSourceSet.name}, version = $botaniaVersion")

// 主工程的编译需要植物魔法的类；植物魔法不反过来引用主工程
tasks.named<JavaCompile>("compileJava") {
    dependsOn(tasks.named("botaniaClasses"))
    classpath += botaniaSourceSet.output
}


// 植物魔法的 mixin 配置没有 refmap，不能随模组加载；共享命名空间的标签以主仓生成结果为准
val sharedTagFiles = listOf(
    "data/forge/tags/items/armors/boots.json",
    "data/forge/tags/items/armors/chestplates.json",
    "data/forge/tags/items/armors/helmets.json",
    "data/forge/tags/items/armors/leggings.json",
    "data/minecraft/tags/blocks/wither_immune.json",
    "data/minecraft/tags/blocks/mineable/axe.json",
    "data/minecraft/tags/blocks/mineable/pickaxe.json",
    "data/minecraft/tags/blocks/mineable/shovel.json",
    "data/minecraft/tags/damage_type/bypasses_armor.json",
    "data/minecraft/tags/items/freeze_immune_wearables.json",
)

val buildBotaniaMod = tasks.register<Jar>("buildBotaniaMod") {
    group = "botania"
    description = "打包 Botania 子模块为独立模组 jar（build/botania/botania-mod.jar）"
    archiveFileName.set(modJar.name)
    destinationDirectory.set(botaniaOut)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    dependsOn(tasks.named("botaniaClasses"))
    from(botaniaSourceSet.output) {
        exclude("botania_xplat.mixins.json", "botania_forge.mixins.json")
        exclude(sharedTagFiles)
    }
    doFirst {
        // 覆盖全局 Jar 配置：植物魔法 jar 不声明主模组的 mixin，也不做包封闭
        manifest.attributes.remove("Sealed")
        manifest.attributes.remove("Name")
        manifest.attributes(
            mapOf(
                "MixinConfigs" to "",
                "Specification-Title" to "Botania",
                "Specification-Version" to botaniaVersion,
                "Specification-Vendor" to "vazkii",
                "Implementation-Title" to "Botania",
                "Implementation-Version" to botaniaVersion,
                "Implementation-Vendor" to "vazkii",
            ),
        )
    }
    doLast {
        require(modJar.isFile) { "Botania 模组 jar 未生成：${modJar.path}" }
        java.util.zip.ZipFile(modJar).use { zf ->
            require(zf.entries().asSequence().any { it.name.startsWith("vazkii/botania/") && it.name.endsWith(".class") }) {
                "Botania 模组 jar 没有任何类"
            }
            require(zf.entries().asSequence().any { it.name == "META-INF/mods.toml" }) {
                "Botania 模组 jar 缺少 mods.toml"
            }
        }
    }
}

tasks.matching { it.name == "jar" }.configureEach { dependsOn(buildBotaniaMod) }

val installBotaniaMod = tasks.register("installBotaniaMod") {
    group = "botania"
    description = "把植物魔法模组 jar 放进各运行目录的 mods"
    dependsOn(buildBotaniaMod)
    doLast {
        listOf("client", "data", "server", "gametest").forEach { name ->
            val dir = file("run/$name/mods")
            dir.mkdirs()
            dir.listFiles()?.filter { it.isFile && it.name.startsWith("botania-mod") && it.extension == "jar" }?.forEach { it.delete() }
            modJar.copyTo(File(dir, modJar.name), overwrite = true)
        }
        logger.lifecycle("Botania: 模组 jar → run/{client,data,server,gametest}/mods")
    }
}

listOf("runClient", "runServer", "runData", "runGameTestServer").forEach { name ->
    tasks.matching { it.name == name }.configureEach { dependsOn(installBotaniaMod) }
}

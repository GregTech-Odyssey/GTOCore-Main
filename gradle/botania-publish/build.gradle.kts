import java.io.OutputStream
import java.util.Properties
import java.util.jar.JarFile

plugins {
    base
    `maven-publish`
    id("com.gto.gtopublishgradleplugin") version "1.0.29"
}

// 独立发布已签名的 SRG 包，避免插件将主仓和 Botania 的 publication 改成同一坐标。
val mainProperties = Properties().apply {
    file("../../gradle.properties").reader(Charsets.UTF_8).use { load(it) }
}
val minecraft = mainProperties.getProperty("minecraft_version")
group = mainProperties.getProperty("mod_group_id")
version = mainProperties.getProperty("botania_version")
val releaseJar = file("../../build/libs/botania-forge-$minecraft-$version.jar")
base.archivesName.set("botania")

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifact(releaseJar)
        }
    }
    repositories {
        maven("https://gtodyssey.com/maven/releases") {
            name = "gtodysseyRepository"
            credentials(PasswordCredentials::class)
        }
    }
}

gtoPublish {
    publishMaven = true
    publishGithub = false
    publishCurseforge = false
    mavenRepoName = "gtodysseyRepository"
    mavenRepoUrl = "releases"
    minecraftVersion = minecraft
    modLoader = "Forge"
}

val verifyBotaniaRelease by tasks.registering {
    group = "verification"
    inputs.file(releaseJar)
    val expectedVersion = project.version.toString()
    doLast {
        JarFile(releaseJar, true).use { jar ->
            val actual = jar.manifest.mainAttributes.getValue("Implementation-Version")
            check(actual == expectedVersion) { "Botania 产物版本 $actual 与 botania_version=$expectedVersion 不一致" }
            for (name in listOf("META-INF/mods.toml", "vazkii/botania/Botania.class")) {
                checkNotNull(jar.getJarEntry(name)) { "Botania 发行包缺少 $name" }
            }
            for (entry in jar.entries()) {
                if (entry.isDirectory || entry.name.startsWith("META-INF/", ignoreCase = true) && entry.name != "META-INF/mods.toml") continue
                jar.getInputStream(entry).use { it.copyTo(OutputStream.nullOutputStream()) }
                check(!entry.codeSigners.isNullOrEmpty()) { "未签名的文件 ${entry.name}，请使用 Build and Sign 产物" }
            }
        }
    }
}

tasks.withType<PublishToMavenRepository>().configureEach {
    dependsOn(verifyBotaniaRelease, "gtoValidate", "gtoCheckMavenVersion")
}
tasks.matching { it.name == "gtoValidate" || it.name == "gtoCheckMavenVersion" }.configureEach {
    dependsOn(verifyBotaniaRelease)
}

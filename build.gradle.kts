plugins {
    id("dev.kikugie.loom-back-compat")
}

version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName = sc.properties["mod.name"]

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    else -> JavaVersion.VERSION_21
}

repositories {
    maven("https://maven.terraformersmc.com/releases/") {
        name = "TerraformersMC"
        content { includeGroup("com.terraformersmc") }
    }
    maven("https://maven.isxander.dev/releases/") {
        name = "isXander"
        content { includeGroup("dev.isxander") }
        // Its Gradle metadata asks for build attributes this project does not have; take the jar alone.
        metadataSources { artifact() }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    loomx.applyMojangMappings()

    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")

    // Optional at runtime: only the settings screen hooks into it.
    modCompileOnly("com.terraformersmc:modmenu:${sc.properties["deps.modmenu"]}")
    // Assigns one controller to each client.
    // 26.x publishes a classifier, 1.21.x puts "-fabric" into the version.
    modCompileOnly("dev.isxander:controlify:${sc.properties["deps.controlify"]}" + if (sc.current.parsed >= "26.1") ":fabric" else "")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Fabric API 0.145 (26.1, 26.1.1) injects an interface into Entity that is missing from its compile classpath.
if (sc.current.parsed < "26.1.2") {
    val stub = sourceSets.create("stub")
    dependencies { compileOnly(stub.output) }
}

loom {
    runConfigs.all {
        // One folder per version, because each needs mods built for it. 26.4 keeps the original "run".
        runDirectory = rootProject.file(if (sc.current.version == "26.4") "run" else "run-${sc.current.version}")

        // Scripted test run: -PdevTest=<run name> [-PdevPrepare=OFF|AUTO|ALWAYS] [-PdevRealPads=true]
        providers.gradleProperty("devTest").orNull?.let { run ->
            jvmArguments.add("-Deasysplitscreen.devTest=$run")
            jvmArguments.add("-Deasysplitscreen.devSkipAccountCheck=true")
            providers.gradleProperty("devPrepare").orNull?.let { jvmArguments.add("-Deasysplitscreen.devPrepare=$it") }
            providers.gradleProperty("devRealPads").orNull?.let { jvmArguments.add("-Deasysplitscreen.devRealPads=$it") }
            providers.gradleProperty("devRounds").orNull?.let { jvmArguments.add("-Deasysplitscreen.devRounds=$it") }
        }
    }
}

java {
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    // Gradle itself needs Java 25; the game of a 1.21.x version runs on Java 21 like it does for players.
    toolchain.languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion.toInt())
}

tasks {
    processResources {
        val props = mapOf(
            "version" to sc.properties["mod.version"],
            "java" to "JAVA_${requiredJava.majorVersion}",
            "java_min" to requiredJava.majorVersion,
            // The merged jar of a family replaces this with the range of all its versions.
            "minecraft_range" to if (sc.current.parsed >= "26.1") ">=26.1 <=26.4.1" else ">=1.21 <=1.21.11",
            "controlify_range" to if (sc.current.parsed >= "26.1") ">=4.0.0" else ">=3.0.0",
            "loader_range" to if (sc.current.parsed >= "26.1") ">=0.20.1" else ">=0.16.0",
        )
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(props) }
    }

    withType<JavaCompile>().configureEach {
        options.release.set(requiredJava.majorVersion.toInt())
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xmaxerrs")
        options.compilerArgs.add("1000")
    }

    withType<Jar> {
        from(rootProject.file("LICENSE"))
    }

    test {
        useJUnitPlatform()
    }
}

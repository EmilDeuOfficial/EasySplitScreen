plugins {
    // The version is set in settings.gradle.kts from gradle.properties.
    id("net.fabricmc.fabric-loom")
}

fun prop(name: String) = providers.gradleProperty(name).get()

version = prop("mod_version")
group = prop("maven_group")
base.archivesName.set(prop("archives_base_name"))

loom {
    splitEnvironmentSourceSets()

    mods {
        register("easysplitscreen") {
            sourceSet(sourceSets["main"])
            sourceSet(sourceSets["client"])
        }
    }

    runs {
        named("client") {
            // Separate from any real game directory.
            runDir("run")

            // Scripted test run: -PdevTest=<run name> [-PdevPrepare=OFF|ALWAYS]
            providers.gradleProperty("devTest").orNull?.let { run ->
                vmArg("-Deasysplitscreen.devTest=$run")
                vmArg("-Deasysplitscreen.devSkipAccountCheck=true")
                providers.gradleProperty("devPrepare").orNull?.let { vmArg("-Deasysplitscreen.devPrepare=$it") }
            }
        }
    }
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
    // Optional at runtime: only the settings screen hooks into it.
    "clientCompileOnly"("com.terraformersmc:modmenu:${prop("modmenu_version")}")
    // Optional at runtime: assigns one controller to each client.
    "clientCompileOnly"("dev.isxander:controlify:${prop("controlify_version")}:fabric")

    minecraft("com.mojang:minecraft:${prop("minecraft_version")}")
    implementation("net.fabricmc:fabric-loader:${prop("loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${prop("fabric_version")}")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    val modVersion = version.toString()
    inputs.property("version", modVersion)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") {
        expand("version" to modVersion)
    }
}

tasks.jar {
    // Same file name scheme as the other mods: Name_version_minecraft.jar
    archiveFileName.set("${prop("archives_base_name")}_${prop("mod_version")}_${prop("minecraft_version")}.jar")
    from("LICENSE")
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(25)
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

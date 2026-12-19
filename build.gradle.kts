plugins {
    // The version is set in settings.gradle.kts from gradle.properties.
    id("net.fabricmc.fabric-loom")
}

fun prop(name: String) = providers.gradleProperty(name).get()

version = "${prop("mod_version")}+${prop("minecraft_version")}"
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

            // Scripted test run: -PdevTest=<run name> [-PdevShader=<shader pack file>]
            providers.gradleProperty("devTest").orNull?.let { run ->
                vmArg("-Deasysplitscreen.devTest=$run")
                vmArg("-Deasysplitscreen.devSkipAccountCheck=true")
                providers.gradleProperty("devShader").orNull?.let { vmArg("-Deasysplitscreen.devShader=$it") }
            }
        }
    }
}

repositories {
    maven("https://maven.terraformersmc.com/releases/") {
        name = "TerraformersMC"
        content { includeGroup("com.terraformersmc") }
    }
}

dependencies {
    // Optional at runtime: only the settings screen hooks into it.
    "clientCompileOnly"("com.terraformersmc:modmenu:${prop("modmenu_version")}")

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

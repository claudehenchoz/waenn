import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    id("com.android.application")
}

val signing = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

val version = providers.gradleProperty("waenn.version").get()

android {
    namespace = "org.henchoz.waenn"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.henchoz.waenn"
        minSdk = 29
        targetSdk = 36
        // 0.1.0 is 100, 1.2.3 is 10203. Android only installs an update if this number is not lower.
        versionCode = version.split(".").map { it.toInt() }.let { (major, minor, patch) -> major * 10000 + minor * 100 + patch }
        versionName = version
    }
    signingConfigs {
        if (signing.isNotEmpty()) create("release") {
            storeFile = rootProject.file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }
    androidResources { noCompress += "ttf" } // the font is memory-mapped, never unpacked
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all { it.systemProperty("waenn.root", rootProject.projectDir.path) }
    }
}

dependencies {
    // The app itself has no dependencies on purpose: less to load means a faster start.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("org.json:json:20240303")
}

/** Turns data/ (JSON) into string constants, so the app starts without reading or parsing any JSON. */
abstract class GenerateData : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val data: DirectoryProperty
    @get:OutputDirectory abstract val out: DirectoryProperty

    @Suppress("UNCHECKED_CAST")
    @TaskAction fun run() {
        fun load(name: String) = JsonSlurper().parse(data.file(name).get().asFile, "UTF-8")
        fun point(p: Any?) = (p as List<Number>).joinToString(",")
        val lines = load("lines.json") as Map<String, Any>
        fun colour(e: Map.Entry<String, Map<String, String>>) =
            listOf(e.key, e.value["background"]!!.drop(1), e.value["text"]!!.drop(1)).joinToString("\t")
        val water = load("water.json") as Map<String, Any>
        val values = linkedMapOf(
            "LINES" to (lines["lines"] as Map<String, Map<String, String>>).entries.joinToString("\n") { colour(it) },
            "DEFAULTS" to (lines["defaults"] as Map<String, Map<String, String>>).entries.joinToString("\n") { colour(it) },
            "NAMES" to (load("names.json") as Map<String, String>).entries.joinToString("\n") { "${it.key}\t${it.value}" },
            "ROUTES" to (load("routes.json") as Map<String, List<String>>).entries.joinToString("\n") { "${it.key}\t${it.value.joinToString("\t")}" },
            "STOPS" to (load("stops.json") as Map<String, Any>).entries.joinToString("\n") { "${it.key}\t${point(it.value).replace(",", "\t")}" },
            "STATIONS" to (load("stations.json") as List<Map<String, Any?>>).joinToString("\n") {
                listOf(it["id"], it["name"], it["x"], it["y"], it["icon"] ?: "").joinToString("\t")
            },
        )
        for (k in listOf("lake", "limmat", "sihl")) values[k.uppercase()] = (water[k] as List<Any>).joinToString(" ") { point(it) }
        val body = values.entries.joinToString("\n") { (k, v) ->
            val s = v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\t", "\\t").replace("\n", "\\n")
            check(v.toByteArray().size < 65535) { "$k is too long for one constant" }
            "    static final String $k = \"$s\";"
        }
        val dir = out.get().asFile.resolve("org/henchoz/waenn").apply { mkdirs() }
        dir.resolve("Raw.java").writeText("package org.henchoz.waenn;\n\n/** Generated from data/ by app/build.gradle.kts. */\nfinal class Raw {\n$body\n}\n")
    }
}

val generateData = tasks.register<GenerateData>("generateData") { data = rootProject.layout.projectDirectory.dir("data") }
androidComponents.onVariants { it.sources.java?.addGeneratedSourceDirectory(generateData, GenerateData::out) }

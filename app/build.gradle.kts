plugins { id("com.android.application") }

val inter by configurations.creating
val fontAssets = tasks.register<Sync>("fontAssets") {
    from(zipTree(inter.elements.map { it.single().asFile })) {
        include("**/InterVariable.ttf", "**/LICENSE.txt", "**/OFL.txt")
        eachFile { path = name }
        includeEmptyDirs = false
    }
    into(layout.buildDirectory.dir("generated/inter"))
    doLast {
        check(destinationDir.resolve("InterVariable.ttf").isFile)
        check(destinationDir.resolve("LICENSE.txt").isFile || destinationDir.resolve("OFL.txt").isFile)
    }
}

val storePath = System.getenv("QUIETTV_KEYSTORE")
android {
    namespace = "dev.quiet.tv"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.quiet.tv"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets["main"].assets.directories.add(layout.buildDirectory.dir("generated/inter").get().asFile.absolutePath)
    if (!storePath.isNullOrBlank()) {
        signingConfigs.create("production") {
            storeFile = file(storePath)
            storePassword = requireNotNull(System.getenv("KEYSTORE_PASSWORD"))
            keyAlias = requireNotNull(System.getenv("KEY_ALIAS"))
            keyPassword = requireNotNull(System.getenv("KEY_PASSWORD"))
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("production") ?: signingConfigs.getByName("debug")
        }
    }
}

tasks.named("preBuild") { dependsOn(fontAssets) }

dependencies {
    inter("rsms:Inter:4.1@zip")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

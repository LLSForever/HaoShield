plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":shared:domain"))
    // Turns a book page from the site into paragraphs. Plain Java, MIT licence.
    implementation(libs.jsoup)
    // Text of the Hong Yin PDFs the site's book reader opens. Text extraction only.
    implementation(libs.pdfbox)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Same bargain as :shared:domain — nothing Android in here, so the rules run on a plain JVM.
tasks.withType<Test>().configureEach {
    useJUnit()
    testLogging { events("passed", "failed", "skipped") }
}

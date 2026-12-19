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
    // PDFBox stays off the phone. Its desktop build refers to java.awt, and the tests
    // are the only place that read a PDF on the JVM.
    testImplementation(libs.pdfbox)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Same bargain as :shared:domain — nothing Android in here, so the rules run on a plain JVM.
tasks.withType<Test>().configureEach {
    useJUnit()
    testLogging { events("passed", "failed", "skipped") }
}

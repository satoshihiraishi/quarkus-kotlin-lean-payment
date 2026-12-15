plugins {
    kotlin("jvm") version "2.1.20"
}

repositories { mavenCentral() }

kotlin { jvmToolchain(21) }

dependencies {
    implementation("io.quarkus:quarkus-arc:3.20.0")
    testImplementation("io.kotest:kotest-runner-junit5:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
}

val casesFile = layout.buildDirectory.file("lean/payments.csv")
val generateExpected by tasks.registering(Exec::class) {
    workingDir("lean")
    commandLine("lean", "--run", "Payment.lean", casesFile.get().asFile.absolutePath)
    inputs.files("lean/Payment.lean", "lean/lean-toolchain")
    outputs.file(casesFile)
    outputs.upToDateWhen { false }
    doFirst { casesFile.get().asFile.parentFile.mkdirs() }
}

tasks.test {
    dependsOn(generateExpected)
    useJUnitPlatform()
    systemProperty("payment.cases", casesFile.get().asFile.absolutePath)
    testLogging { events("passed", "failed") }
}

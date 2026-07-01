plugins {
    kotlin("jvm") version "2.4.0"
    kotlin("plugin.spring") version "2.4.0"
    id("org.springframework.boot") version "4.1.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "br.com.sentinel"
version = "1.1.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

springBoot {
    mainClass.set("br.com.sentinel.SentinelApplicationKt")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

sourceSets {
    main {
        resources {
            srcDir(layout.buildDirectory.dir("generated-resources/lore"))
        }
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("dev.langchain4j:langchain4j-ollama:1.17.0")
    implementation("org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0")
    implementation("com.github.ben-manes.caffeine:caffeine:3.2.3")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(kotlin("test"))
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.register<JavaExec>("indexLore") {
    dependsOn(tasks.named("compileKotlin"))
    mainClass.set("br.com.sentinel.lore.LoreIndexGeneratorKt")
    classpath = files(layout.buildDirectory.dir("classes/kotlin/main")) + configurations.runtimeClasspath.get()
    args(
        layout.projectDirectory.dir("lore").asFile.absolutePath,
        layout.buildDirectory.file("generated-resources/lore/generated/lore-index.json").get().asFile.absolutePath,
    )
}

tasks.named("processResources") {
    dependsOn("indexLore")
}


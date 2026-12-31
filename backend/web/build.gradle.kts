plugins {
    id("org.springframework.boot")
    id("org.asciidoctor.jvm.convert")
}

description = "Web"

extra["snippetsDir"] = file("build/generated-snippets")

val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    implementation(project(":domain"))
    implementation(project(":application"))
    implementation(project(":infrastructure"))

    implementation("org.jspecify:jspecify")
    implementation("org.openapitools:jackson-databind-nullable:0.2.13")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui")

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client")
    implementation("org.springframework.security:spring-security-oauth2-jose")

    developmentOnly("org.springframework.boot:spring-boot-devtools")
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    annotationProcessor(
        "org.springframework.boot:spring-boot-configuration-processor"
    )


    testImplementation(project(":test-fixtures"))

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-restdocs")
    testImplementation("org.springframework.restdocs:spring-restdocs-mockmvc")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")

    testImplementation("org.springframework.boot:spring-boot-starter-jackson")

    add(mockitoAgent.name, "org.mockito:mockito-core")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    outputs.dir(project.extra["snippetsDir"]!!)
}

tasks.asciidoctor {
    inputs.dir(project.extra["snippetsDir"]!!)
    dependsOn(tasks.test)
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    systemProperty("spring.profiles.active", "local")
}

val e2e = sourceSets.create("e2e") {
    compileClasspath += sourceSets.main.get().runtimeClasspath
}

tasks.register<org.springframework.boot.gradle.tasks.run.BootRun>("e2eBootRun") {
    group = "application"
    description = "Runs the local backend for Cypress end-to-end tests."
    mainClass.set("nl.tijsbeek.e2e.E2eApplication")
    classpath(e2e.output, sourceSets.main.get().runtimeClasspath)
    systemProperty("spring.profiles.active", "local")
    environment("COMPOSE_PROJECT_NAME", "homepage-e2e")
}

val e2eBootJar = tasks.register<org.springframework.boot.gradle.tasks.bundling.BootJar>("e2eBootJar") {
    archiveClassifier.set("e2e")
    mainClass.set("nl.tijsbeek.e2e.E2eApplication")
    targetJavaVersion.set(provider { java.targetCompatibility })
    classpath(sourceSets.main.get().output, configurations.named("productionRuntimeClasspath"), e2e.output)
}

tasks.register<Sync>("prepareE2eBackend") {
    group = "verification"
    description = "Stages the application and JaCoCo agent for end-to-end coverage."
    into(layout.buildDirectory.dir("e2e"))

    from(e2eBootJar) {
        rename { "application.jar" }
    }
    from({
        configurations["jacocoAgent"].map { zipTree(it) }
    }) {
        include("jacocoagent.jar")
    }
}

repositories {
    mavenCentral()
}

val plantuml = configurations.create("plantuml")

dependencies {
    // The standalone CLI jar contains the Smetana renderer used by this task.
    add(plantuml.name, "net.sourceforge.plantuml:plantuml:1.2026.8@jar")
}

val diagramSources = fileTree("UML") {
     include("**/*.puml")
}
val diagramOutput = layout.projectDirectory.dir("modules/ROOT/images/diagrams")

tasks.register<JavaExec>("renderDiagrams") {
    group = "documentation"
    description = "Render all PlantUML diagrams under UML to SVG for Antora."
    classpath = plantuml
    mainClass = "net.sourceforge.plantuml.Run"
    systemProperty("java.awt.headless", "true")
    systemProperty("PLANTUML_SECURITY_PROFILE", "SANDBOX")
    inputs.files(diagramSources).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(diagramOutput)
    doFirst {
        val duplicateNames = diagramSources.files.groupBy { it.nameWithoutExtension }
            .filterValues { it.size > 1 }
        check(duplicateNames.isEmpty()) {
            "PlantUML sources must have unique SVG output names: ${duplicateNames.values}"
        }
    }
    args(
        "--svg", "--no-error-image", "--disable-metadata",
        "--charset", "UTF-8",
        "--pragma", "layout=smetana",
        "--output-dir", diagramOutput.asFile.absolutePath,
    )
    args(diagramSources.files.sorted().map { it.absolutePath })
}

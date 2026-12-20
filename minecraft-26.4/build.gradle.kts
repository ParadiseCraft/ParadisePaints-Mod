plugins { id("net.fabricmc.fabric-loom") }
version = rootProject.version
group = rootProject.group
val game = "26.4"
val loader = "0.20.1"
val api = "0.169.3+26.4"
base { archivesName = "paradisepaints-fabric" }
loom {
    splitEnvironmentSourceSets()
    mods {
        create("paradisepaints") {
            sourceSet(sourceSets.main.get())
            sourceSet(sourceSets["client"])
        }
    }
}
dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    minecraft("com.mojang:minecraft:$game")
    implementation("net.fabricmc:fabric-loader:$loader")
    implementation("net.fabricmc.fabric-api:fabric-api:$api")
}
val adaptClient = tasks.register<Sync>("adaptClient") {
    inputs.file(project.buildFile)
    from(rootProject.file("src/client/java"))
    exclude("**/CanvasTexture.java")
    into(layout.buildDirectory.dir("generated/client"))
    filteringCharset = "UTF-8"
    filter { line: String ->
        val adapted = line
            .replace("extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta) {",
                "extractRenderState(GuiGraphicsExtractor g) { int mouseX=g.mouseX(),mouseY=g.mouseY();")
            .replace("super.extractRenderState(g,mouseX,mouseY,delta)", "super.extractRenderState(g)")
        val setters = Regex("""(\w+)\.visible=([^;]+);""").replace(adapted) {
            "${it.groupValues[1]}.setVisible(${it.groupValues[2]});"
        }
        Regex("""(\w+)\.visible\b""").replace(setters) { "${it.groupValues[1]}.isVisible()" }
    }
}
sourceSets.main {
    java.srcDir(rootProject.file("src/main/java"))
    resources.srcDir(rootProject.file("src/main/resources"))
}
sourceSets["client"].java.srcDir(adaptClient)
sourceSets["client"].java.srcDir("src/client/java")
sourceSets.test {
    java.srcDir(rootProject.file("src/test/java"))
    compileClasspath += sourceSets["client"].output + sourceSets["client"].compileClasspath
    runtimeClasspath += sourceSets["client"].output + sourceSets["client"].runtimeClasspath
}
tasks.test { useJUnitPlatform() }
java { toolchain.languageVersion = JavaLanguageVersion.of(25) }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.release = 25 }
tasks.processResources {
    val values = mapOf("version" to project.version, "minecraft_version" to ">=26.4 <=26.4.1", "loader_version" to loader)
    inputs.properties(values)
    filesMatching("fabric.mod.json") { expand(values) }
}
tasks.withType<Jar>().configureEach { archiveVersion = "${project.version}+mc26.4.x" }

plugins {
    java
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = "dev.patric"
version = "0.1.0-v1"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://oss.sonatype.org/content/groups/public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")

    // Text + formatting
    implementation("net.kyori:adventure-text-minimessage:4.17.0")

    // Command framework (Cloud Paper)
    implementation("cloud.commandframework:cloud-paper:1.8.4")

    // Config: use Bukkit YamlConfiguration (no extra deps)

    // Database for future stats (SQLite + Jdbi)
    implementation("org.xerial:sqlite-jdbc:3.46.0.1")
    implementation("org.jdbi:jdbi3-core:3.45.1")

    // PlaceholderAPI (softdepend)
    compileOnly("me.clip:placeholderapi:2.11.6")

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.mockito:mockito-core:5.11.0")
    testImplementation("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
}

tasks.test {
    useJUnitPlatform()
}

tasks.shadowJar {
    archiveClassifier.set("")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    // Note: Relocations disabled due to ASM Java 21 limitation in Shadow 8.1.1.
    // Consider upgrading Shadow when available and re-enabling relocations.
}

tasks.register<Copy>("copyPlugin") {
    dependsOn(tasks.shadowJar)
    from(tasks.shadowJar.get().archiveFile)
    val out = System.getenv("PAPER_PLUGINS_DIR") ?: "run/plugins"
    into(out)
}

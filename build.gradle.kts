import nu.studer.gradle.jooq.JooqEdition

buildscript {
    repositories { mavenCentral() }
    dependencies {
        classpath("org.flywaydb:flyway-database-postgresql:12.1.1")
        classpath("org.postgresql:postgresql:42.7.10")
    }
}

plugins {
    java
    application
    id("org.flywaydb.flyway") version "12.1.1"
    id("nu.studer.jooq") version "10.2.1"
}

group = "com.ggalmazor"
version = "0.1.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

application {
    mainClass = "com.ggalmazor.workbench.App"
}

repositories {
    mavenCentral()
}

val dbUrl      = System.getenv("DB_URL")      ?: "jdbc:postgresql://localhost:5432/workbench"
val dbUser     = System.getenv("DB_USER")     ?: "workbench"
val dbPassword = System.getenv("DB_PASSWORD") ?: "workbench"

dependencies {
    // Web
    implementation("io.javalin:javalin:7.1.0")
    implementation("io.javalin:javalin-rendering-jte:7.1.0")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.18.3")

    // Templates
    implementation("gg.jte:jte:3.2.3")

    // Database
    implementation("org.jooq:jooq:3.20.3")
    implementation("org.postgresql:postgresql:42.7.10")
    implementation("com.zaxxer:HikariCP:7.0.2")

    // Downsampling algorithms
    implementation("com.ggalmazor:downsampling:25.2.0")

    // Logging
    implementation("ch.qos.logback:logback-classic:1.5.18")

    // jOOQ code-generation driver (build-time only)
    jooqGenerator("org.postgresql:postgresql:42.7.10")

    // Test
    testImplementation(platform("org.junit:junit-bom:5.12.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.assertj:assertj-core:3.27.3")
    testImplementation("org.flywaydb:flyway-core:12.1.1")
    testImplementation("org.flywaydb:flyway-database-postgresql:12.1.1")
}

// ---------------------------------------------------------------------------
// Flyway – applies migrations against the local workbench database
// ---------------------------------------------------------------------------
flyway {
    url = dbUrl
    user = dbUser
    password = dbPassword
    locations = arrayOf("filesystem:${projectDir}/src/main/resources/db/migration")
}

// ---------------------------------------------------------------------------
// jOOQ – generates type-safe classes from the live schema
// Run ./gradlew setup (starts with flywayMigrate) before the first build.
// ---------------------------------------------------------------------------
jooq {
    version = "3.20.3"
    edition = JooqEdition.OSS
    configurations {
        create("main") {
            // Do not auto-run code-gen before every compileJava – run setup once.
            generateSchemaSourceOnCompilation = false
            jooqConfiguration.apply {
                jdbc.apply {
                    driver = "org.postgresql.Driver"
                    this.url = dbUrl
                    this.user = dbUser
                    this.password = dbPassword
                }
                generator.apply {
                    database.apply {
                        name = "org.jooq.meta.postgres.PostgresDatabase"
                        inputSchema = "public"
                        excludes = "flyway_schema_history"
                    }
                    generate.apply {
                        isDeprecated = false
                        isRecords = true
                        isFluentSetters = true
                    }
                    target.apply {
                        packageName = "com.ggalmazor.workbench.db.generated"
                        directory = layout.buildDirectory.dir("generated/jooq").get().asFile.path
                    }
                }
            }
        }
    }
}

// Generated sources must be on the compile classpath even without auto-gen.
sourceSets.main {
    java.srcDir(layout.buildDirectory.dir("generated/jooq"))
}

// generateJooq depends on migrations being applied first.
tasks.named("generateJooq") {
    dependsOn("flywayMigrate")
}

// Convenience: one command to bootstrap the dev environment.
tasks.register("setup") {
    group = "development"
    description = "Applies Flyway migrations and regenerates jOOQ classes (requires running DB)"
    dependsOn("generateJooq")
}

tasks.test {
    useJUnitPlatform()
}

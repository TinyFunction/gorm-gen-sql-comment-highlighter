plugins {
    id("java")
    id("org.jetbrains.intellij.platform")
}

group = "com.shopline.gormgen"
version = "0.1.0"

val localIdePath = providers.gradleProperty("localIdePath").orElse("/Applications/GoLand.app")

dependencies {
    intellijPlatform {
        local(localIdePath.get())
        bundledPlugin("org.jetbrains.plugins.go")
        bundledPlugin("com.intellij.database")
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

intellijPlatform {
    buildSearchableOptions = false

    pluginConfiguration {
        id = "com.shopline.gormgen.sql.comment.highlighter"
        name = "GORM Gen SQL Comment Highlighter"

        ideaVersion {
            sinceBuild = "253"
            untilBuild = provider { null }
        }
    }
}

tasks {
    withType<JavaCompile> {
        options.encoding = "UTF-8"
    }

    wrapper {
        gradleVersion = "9.0.0"
        distributionType = Wrapper.DistributionType.BIN
    }
}

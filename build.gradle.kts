buildscript {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven(url = "https://maven.aliyun.com/repository/public")
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.0")
    }
}

apply(plugin = "org.jetbrains.kotlin.jvm")

repositories {
    mavenCentral()
    maven(url = "https://maven.aliyun.com/repository/public")
    maven(url = "https://jitpack.io")
}

dependencies {
    // 通过 includeBuild 解析本地 RW-HPS 项目依赖
    compileOnly("com.deng-rui:RW-HPS-Server-Core:3.0.0+")
    implementation(kotlin("stdlib"))
}

kotlin {
    compilerOptions {
        // 与 RW-HPS 主项目保持一致
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

tasks.jar {
    // 把 plugin.json 打包到 JAR 根目录
    from("src/main/resources") {
        include("plugin.json")
    }

    // 打包编译后的 class 文件
    from(sourceSets.main.get().output)

    manifest {
        attributes(mapOf(
            "Implementation-Title" to "NonAggressionTreaty",
            "Implementation-Version" to "1.0.0",
            "Implementation-Vendor" to "RW-HPS Plugin"
        ))
    }
}

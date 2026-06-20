pluginManagement {
    repositories {
        // 本地已缓存 Kotlin 2.0.0 插件，优先使用本地缓存
        // 如果离线构建失败，请确保 Gradle 能访问以下仓库之一
        maven(url = "https://maven.aliyun.com/repository/public")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven(url = "https://maven.aliyun.com/repository/public")
        maven(url = "https://jitpack.io")
        mavenCentral()
    }
}

// 组合构建：直接引用本地 RW-HPS 项目（已存在于 D:\rw\RW-HPS）
// 这样无需联网下载 Server-Core 依赖
includeBuild("D:/rw/RW-HPS") {
    dependencySubstitution {
        substitute(module("com.deng-rui:RW-HPS-Server-Core")).using(project(":Server-Core"))
    }
}

rootProject.name = "NonAggressionTreaty"

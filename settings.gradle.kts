pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "GeminiJoyride"

include(
    ":app",
    ":core",
    ":gemini",
    ":screen-capture",
    ":accessibility",
    ":session",
    ":voice",
    ":storage",
    ":ui",
    ":testing",
)

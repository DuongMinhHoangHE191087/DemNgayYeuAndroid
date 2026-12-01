pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    maven("https://maven-central.storage-download.googleapis.com/maven2") // Google mirror of Maven Central: repo1 rate-limits CI (HTTP 429)
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2") // Google mirror of Maven Central: repo1 rate-limits CI (HTTP 429)
    mavenCentral()
    maven {
      url = uri("https://artifacts.applovin.com/android")
      content { includeGroupByRegex("com\\.applovin.*") }
    }
    // Kept even though the AdMob-side chartboost/mintegral adapters were trimmed (Task 1 of
    // the ads-monetization-sdk-compliance plan): appplugin's AppLovin MAX block (out of scope,
    // untouched) still declares com.applovin.mediation:chartboost-adapter/mintegral-adapter,
    // which pull in these two networks' own SDKs from these same repos. Removing this repo
    // broke `:app:debugRuntimeClasspath` resolution — caught by actually running the build,
    // not just by grepping for source references (there are none; the failure is transitive).
    maven {
      url = uri("https://cboost.jfrog.io/artifactory/chartboost-ads/")
      content {
        includeGroup("com.chartboost")
        includeGroup("com.iab.omid.library")
      }
    }
    maven {
      url = uri("https://dl-maven-android.mintegral.com/repository/mbridge_android_sdk_oversea")
      content { includeGroup("com.mbridge.msdk.oversea") }
    }
  }
}

rootProject.name = "InLove"

include(":app")
include(":shared")
// SDK nội bộ: ưu tiên APPPLUGIN_DIR, rồi ./appplugin, rồi bản clone cạnh repo (../appplugin).
includeBuild(System.getenv("APPPLUGIN_DIR") ?: if (file("appplugin").exists()) "appplugin" else "../appplugin") {
  dependencySubstitution {
    substitute(module("com.app.plugin:appplugin")).using(project(":"))
  }
}


plugins { id("com.android.application") }

android {
    namespace = "com.babyfeiji.thunderforce"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.babyfeiji.thunderforce"
        minSdk = 24
        targetSdk = 35
        versionCode = 30
        versionName = "30.0.0"
    }

    signingConfigs {
        create("release") {
            val p = System.getenv("CM_KEYSTORE_PATH")
            if (!p.isNullOrBlank()) {
                storeFile = file(p)
                storePassword = System.getenv("CM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CM_KEY_ALIAS")
                keyPassword = System.getenv("CM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (!System.getenv("CM_KEYSTORE_PATH").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

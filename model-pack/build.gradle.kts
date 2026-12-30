plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("model_pack")
    dynamicDelivery {
        deliveryType.set("install-time")
    }
}

val verifyModelArtifact by tasks.registering(Exec::class) {
    group = "verification"
    description = "Verify an experimental model only when its historical Android descriptor is available."
    workingDir = rootDir
    commandLine(
        "python3",
        "scripts/stage_android_model_artifact.py",
        "verify",
        "--require-artifact",
    )
}

// Historical experiment only: the Android descriptor is absent in the backendless tree.
// Ordinary :app bundles do not deliver this pack.

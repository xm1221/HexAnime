plugins {
    id("hexanime.platform")
}

architectury {
    forge()
}

loom {
    forge {
        convertAccessWideners = true
        extraAccessWideners.add(loom.accessWidenerPath.get().asFile.name)

        mixinConfig(
            "hexanime-common.mixins.json",
            "hexanime-forge.mixins.json",
        )
    }

}

hexanimeModDependencies {
    // expand versions in mods.toml
    filesMatching.add("META-INF/mods.toml")

    // transform Gradle version ranges into a Forge-compatible format
    anyVersion = ""
    mapVersions {
        replace(Regex("""\](\S+)"""), "($1")
        replace(Regex("""(\S+)\["""), "$1)")
    }

    // CurseForge/Modrinth mod dependency metadata
    requires("architectury-api")
    requires("cloth-config")
    requires(curseforge = "hexcasting", modrinth = "hex-casting")
    // KosmX playerAnimator — players download it; do not bundle.
    requires(curseforge = "playeranimator", modrinth = "playeranimator")
    requires("kotlin-for-forge")
}

dependencies {
    modApi(libs.mielib.forge) { isTransitive = false }
    include(libs.mielib.forge)

    forge(libs.forge)
    modApi(libs.architectury.forge)

    implementation(libs.kotlin.forge)

    modApi(libs.hexcasting.forge) { isTransitive = false }
    // Hex Casting dependencies
    // we use modLocalRuntime to add these to the development runtime, but not at compile time or for consumers of this project
    modLocalRuntime(libs.paucal.forge)
    modLocalRuntime(libs.patchouli.forge)
    modLocalRuntime(libs.caelus)
    modLocalRuntime(libs.inline.forge) { isTransitive = false }

    modApi(libs.clothConfig.forge)

    libs.mixinExtras.common.also {
        compileOnly(it)
        annotationProcessor(it)
    }

    libs.mixinExtras.forge.also {
        localRuntime(it)
        include(it)
    }

    // KosmX playerAnimator — modImplementation only (compile + dev runtime). No include / Jar-in-Jar, no shadow.
    modImplementation(libs.playerAnim.forge)
}

tasks {
    shadowJar {
        exclude("fabric.mod.json")
    }
}

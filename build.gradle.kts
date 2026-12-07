import com.android.build.gradle.BaseExtension
import com.lagradost.cloudstream3.gradle.CloudstreamExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

buildscript {
    repositories {
        google()
        mavenCentral()
        // Shitpack repo which contains our tools and dependencies
        maven("https://jitpack.io")
    }

    dependencies {
        classpath("com.android.tools.build:gradle:8.7.3")
        // Cloudstream gradle plugin which makes everything work and builds plugins
        classpath("com.github.recloudstream:gradle:-SNAPSHOT")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.0")
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

fun Project.cloudstream(configuration: CloudstreamExtension.() -> Unit) = extensions.getByName<CloudstreamExtension>("cloudstream").configuration()

fun Project.android(configuration: BaseExtension.() -> Unit) = extensions.getByName<BaseExtension>("android").configuration()

subprojects {
    apply(plugin = "com.android.library")
    apply(plugin = "kotlin-android")
    apply(plugin = "com.lagradost.cloudstream3.gradle")

    cloudstream {
        // when running through github workflow, GITHUB_REPOSITORY should contain current repository name
        setRepo(System.getenv("GITHUB_REPOSITORY") ?: "ahandro1/cloudstream-random-episode-plugin")
    }

    android {
        namespace = "com.randomepisode"

        defaultConfig {
            minSdk = 21
            compileSdkVersion(35)
            targetSdk = 35
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_1_8
            targetCompatibility = JavaVersion.VERSION_1_8
        }

        tasks.withType<KotlinJvmCompile> {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_1_8) // Required
                freeCompilerArgs.addAll(
                    "-Xno-call-assertions",
                    "-Xno-param-assertions",
                    "-Xno-receiver-assertions",
                    "-Xskip-metadata-version-check"
                )
            }
        }
    }

    dependencies {
        val cloudstream by configurations
        val implementation by configurations
        val compileOnly by configurations

        // Stubs for all cloudstream classes
        cloudstream("com.lagradost:cloudstream3:pre-release")

        implementation(kotlin("stdlib")) // Adds Standard Kotlin Features
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3") // Coroutines

        // The CloudStream stubs do not contain AndroidX or Material classes, but the app ships
        // them at runtime. compileOnly lets us build against them without bundling a second copy.
        // These are older than the app's versions on purpose: newer ones need compileSdk 36, and
        // the APIs used here (fragment callbacks, ViewModelProvider, LiveData, MaterialButton,
        // RecyclerView layout managers) have been stable for years.
        compileOnly("androidx.fragment:fragment-ktx:1.6.2")
        compileOnly("androidx.lifecycle:lifecycle-livedata-ktx:2.6.2")
        compileOnly("androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2")
        compileOnly("androidx.recyclerview:recyclerview:1.3.2")
        compileOnly("androidx.appcompat:appcompat:1.6.1")
        compileOnly("com.google.android.material:material:1.11.0")
        // CloudStream's fragments extend BaseFragment<T : ViewBinding>; the compiler needs the
        // ViewBinding type to resolve their class hierarchy.
        compileOnly("androidx.databinding:viewbinding:8.7.3")
    }
}

task<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

package app.marlboroadvance.mpvex.di

import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.repository.introdb.IntroDbRepository
import app.marlboroadvance.mpvex.repository.wyzie.WyzieSearchRepository
import app.marlboroadvance.mpvex.update.UpdateManager
import okhttp3.OkHttpClient
import org.koin.dsl.module
import org.koin.android.ext.koin.androidContext
import java.util.concurrent.TimeUnit

val domainModule = module {
    single {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
    single { WyzieSearchRepository(androidContext(), get(), get(), get(), get()) }
    single { IntroDbRepository(get(), get()) {
            androidContext().resources.openRawResource(R.raw.anime_parts).bufferedReader().use { it.readText() }
        }
    }
    single { UpdateManager(androidContext(), get(), get()) }
}

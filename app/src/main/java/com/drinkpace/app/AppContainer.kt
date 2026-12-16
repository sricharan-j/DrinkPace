package com.drinkpace.app

import android.content.Context
import com.drinkpace.app.data.DataStoreHydrationRepository
import com.drinkpace.app.domain.HydrationRepository

/** App-scoped dependencies; all entry points resolve the same repository instance. */
class AppContainer(context: Context) {
    val hydrationRepository: HydrationRepository = DataStoreHydrationRepository(context.applicationContext)
}

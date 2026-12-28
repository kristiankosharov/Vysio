package com.vysio.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

/**
 * A ViewModelStore per open route. Without it every ViewModel belongs to the Activity, so each note ever opened kept
 * its ViewModel, and its work, until the app closed. Itself a ViewModel, so the stores survive a rotation.
 */
class RouteStores : ViewModel() {
    private val stores = mutableMapOf<String, ViewModelStore>()

    fun store(route: String): ViewModelStore = stores.getOrPut(route) { ViewModelStore() }

    /** Clears the ViewModels of every route that isn't in [open] any more. */
    fun keepOnly(open: Set<String>) {
        (stores.keys - open).forEach { stores.remove(it)?.clear() }
    }

    override fun onCleared() = keepOnly(emptySet())
}

/** ViewModels asked for in [content] live as long as [route] is open. Hilt still builds them, through the Activity's factory. */
@Composable
fun RouteScope(stores: RouteStores, route: String, content: @Composable () -> Unit) {
    val activity = checkNotNull(LocalViewModelStoreOwner.current) as HasDefaultViewModelProviderFactory
    val owner = remember(activity, stores, route) {
        object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory by activity {
            override val viewModelStore = stores.store(route)
        }
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

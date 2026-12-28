package com.vysio.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RouteStoresTest {
    private val cleared = mutableListOf<String>()

    private inner class Probe(val name: String) : ViewModel() {
        override fun onCleared() { cleared += name }
    }

    private fun RouteStores.open(route: String) = ViewModelProvider(
        store(route),
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>) = Probe(route) as T
        },
    )[Probe::class.java]

    @Test fun aClosedNotesViewModelIsClearedAndAnOpenOneKept() {
        val stores = RouteStores()
        var nav = TabStacks().open("note/1").open("note/2")
        val first = stores.open("note/1")
        stores.open("note/2")
        stores.keepOnly(nav.routes) // a rotation: both still open
        assertEquals(emptyList<String>(), cleared)

        nav = nav.back()!!
        stores.keepOnly(nav.routes)
        assertEquals(listOf("note/2"), cleared)
        assertSame(first, stores.open("note/1")) // under it all along
        stores.open("note/2") // opened again: a new one
        nav = nav.select(Tab.TASKS) // another tab: still open there
        stores.keepOnly(nav.routes + "note/2")
        assertEquals(1, cleared.size)
    }

    @Test fun closingTheAppClearsThemAll() {
        val stores = RouteStores()
        val app = ViewModelStore().apply { put("stores", stores) }
        stores.open("note/1")
        stores.open("note/2")
        app.clear()
        assertEquals(setOf("note/1", "note/2"), cleared.toSet())
    }
}

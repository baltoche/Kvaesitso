package de.mm20.launcher2.ui.settings.searchactions

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.mm20.launcher2.searchactions.SearchActionService
import de.mm20.launcher2.searchactions.builders.CustomizableSearchActionBuilder
import de.mm20.launcher2.searchactions.builders.SearchActionBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

class SearchActionsSettingsScreenVM : ViewModel(), KoinComponent {
    private val searchActionService: SearchActionService by inject()

    val searchActions = searchActionService
        .getSearchActionBuilders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    val disabledActions = searchActionService
        .getDisabledActionBuilders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    fun addAction(searchAction: SearchActionBuilder) {
        viewModelScope.launch {
            searchActionService.updateSearchActionBuilders { actions ->
                actions.filter { it.key != searchAction.key } + searchAction
            }
            showCreateDialog.value = false
        }
    }

    fun removeAction(searchAction: SearchActionBuilder) {
        viewModelScope.launch {
            searchActionService.updateSearchActionBuilders { actions ->
                actions.filter { it.key != searchAction.key }
            }
            showEditDialogFor.value = null
            if (searchAction is CustomizableSearchActionBuilder && searchAction.customIcon != null) {
                withContext(Dispatchers.IO) {
                    File(searchAction.customIcon).delete()
                }
            }
        }
    }

    fun updateAction(old: SearchActionBuilder, new: SearchActionBuilder) {
        viewModelScope.launch {
            searchActionService.updateSearchActionBuilders { actions ->
                replaceAction(actions, old, new)
            }
            showEditDialogFor.value = null
        }
    }

    fun moveItem(fromIndex: Int, toIndex: Int) {
        val current = searchActions.value
        if (fromIndex !in current.indices || toIndex !in current.indices) return

        viewModelScope.launch {
            searchActionService.updateSearchActionBuilders { actions ->
                if (fromIndex !in actions.indices || toIndex !in actions.indices) {
                    return@updateSearchActionBuilders actions
                }
                actions.toMutableList().apply {
                    val item = removeAt(fromIndex)
                    add(toIndex, item)
                }
            }
        }
    }

    val showEditDialogFor = mutableStateOf<CustomizableSearchActionBuilder?>(null)
    val showCreateDialog = mutableStateOf(false)

    fun editAction(action: CustomizableSearchActionBuilder) {
        showEditDialogFor.value = action
    }

    fun createAction() {
        showCreateDialog.value = true
    }

    fun dismissDialogs() {
        showCreateDialog.value = false
        showEditDialogFor.value = null
    }

}

internal fun replaceAction(
    actions: List<SearchActionBuilder>,
    old: SearchActionBuilder,
    new: SearchActionBuilder,
): List<SearchActionBuilder> {
    val result = mutableListOf<SearchActionBuilder>()
    var replaced = false

    for (action in actions) {
        if (action.key == old.key || action.key == new.key) {
            if (!replaced) {
                result += new
                replaced = true
            }
        } else {
            result += action
        }
    }

    if (!replaced) result += new
    return result
}

package com.zhuangtailan.helper.app.state

import com.zhuangtailan.helper.data.Route

sealed interface UiEvent {
    data class ShowToast(val message: UiText, val long: Boolean = false) : UiEvent
//    data class ShowSnackbar(val message: String) : UiEvent
    object NavigateBack : UiEvent
    data class NavigateTo(val route: Route) : UiEvent
}
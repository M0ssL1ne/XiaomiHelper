package com.zhuangtailan.helper.app.state

import androidx.lifecycle.ViewModel
import com.zhuangtailan.helper.app.repository.GlobalPreferencesRepository

class GlobalUIViewModel(
    private val repo: GlobalPreferencesRepository
) : ViewModel() {
    val configFlow = repo.uiConfigFlow
}
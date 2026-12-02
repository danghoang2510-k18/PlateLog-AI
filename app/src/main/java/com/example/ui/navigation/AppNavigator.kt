package com.example.ui.navigation

import com.example.data.model.UserRecipe
import com.example.ui.viewmodel.BepViewModel

enum class MainTab {
    HOME,
    EXPLORE,
    AI_SCAN,
    SAVED,
    PROFILE
}

interface AppNavigator {
    fun currentViewModel(): BepViewModel?
    fun openAccountLogin()
    fun signInDemoAccount()
    fun switchTab(tab: MainTab, exploreCommunity: Boolean = false)
    fun openConfirmIngredients()
    fun openAiSuggestions()
    fun openRecipeDetail(recipe: UserRecipe)
    fun openLiveCooking()
    fun openCreateRecipe()
    fun openNotifications()
    fun popBack()
    fun showMessage(message: String)
}

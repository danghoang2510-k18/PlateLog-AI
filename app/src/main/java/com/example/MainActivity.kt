package com.example

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.credentials.CredentialManager
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.model.UserRecipe
import com.example.databinding.ActivityMainBinding
import com.example.ui.fragment.AiScanFragment
import com.example.ui.fragment.AiSuggestionsFragment
import com.example.ui.fragment.AuthFragment
import com.example.ui.fragment.ConfirmIngredientsFragment
import com.example.ui.fragment.CreateRecipeFragment
import com.example.ui.fragment.ExploreFragment
import com.example.ui.fragment.HomeFragment
import com.example.ui.fragment.LiveCookingFragment
import com.example.ui.fragment.LoginFragment
import com.example.ui.fragment.NotificationsFragment
import com.example.ui.fragment.ProfileFragment
import com.example.ui.fragment.RecipeDetailFragment
import com.example.ui.fragment.SavedFragment
import com.example.ui.navigation.AppNavigator
import com.example.ui.navigation.MainTab
import com.example.ui.viewmodel.BepViewModel
import com.example.ui.viewmodel.BepViewModelFactory
import com.example.util.AuthHelper
import com.example.util.configureAppCheck
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), AppNavigator {

    private lateinit var binding: ActivityMainBinding
    private lateinit var credentialManager: CredentialManager

    private var activeUid: String? = null
    private var activeViewModel: BepViewModel? = null
    private var toastJob: Job? = null
    private var isShowingSignedOut = false
    private var isDemoSession = false
    private var currentTab: MainTab = MainTab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check before UI, ViewModels, or any Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        credentialManager = CredentialManager.create(this)

        setupWindowInsets()
        setupBottomBarListeners()

        supportFragmentManager.addOnBackStackChangedListener {
            updateBottomBarVisibility()
        }

        // Silent auto sign-in attempt on cold start
        AuthHelper.attemptAutoSignIn(
            context = this,
            credentialManager = credentialManager,
            scope = lifecycleScope,
            onAuthSuccess = { /* handled reactively by authStateFlow */ },
            onUnauthenticated = { /* handled reactively by authStateFlow */ }
        )

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                AuthHelper.authStateFlow().collect { user ->
                    val newUid = user?.uid
                    if (newUid == null) {
                        if (!isDemoSession) onSignedOutState()
                    } else if (newUid != activeUid) {
                        onSignedInState(newUid)
                    }
                }
            }
        }
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.fragmentContainer.updatePadding(top = sysBars.top)
            binding.bottomNavContainer.updatePadding(bottom = sysBars.bottom)
            updateContainerBottomMargin(sysBars.bottom)
            insets
        }
    }

    private fun updateContainerBottomMargin(bottomInsetPx: Int = 0) {
        val barVisible = binding.bottomNavContainer.visibility == View.VISIBLE
        val barHeightPx = if (barVisible) (76 * resources.displayMetrics.density).toInt() + bottomInsetPx else bottomInsetPx
        binding.fragmentContainer.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            bottomMargin = barHeightPx
        }
    }

    private fun setupBottomBarListeners() {
        binding.navHome.setOnClickListener { switchTab(MainTab.HOME) }
        binding.navExplore.setOnClickListener { switchTab(MainTab.EXPLORE) }
        binding.navAiScanBtn.setOnClickListener { switchTab(MainTab.AI_SCAN) }
        binding.navAiLabelArea.setOnClickListener { switchTab(MainTab.AI_SCAN) }
        binding.navSaved.setOnClickListener { switchTab(MainTab.SAVED) }
        binding.navProfile.setOnClickListener { switchTab(MainTab.PROFILE) }
    }

    private fun onSignedOutState() {
        isDemoSession = false
        toastJob?.cancel()
        toastJob = null
        val wasSignedInOrInit = activeUid != null || !isShowingSignedOut
        activeUid = null
        activeViewModel = null
        if (!wasSignedInOrInit) return
        isShowingSignedOut = true
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        binding.bottomNavContainer.visibility = View.GONE
        updateContainerBottomMargin()
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, AuthFragment(), "AUTH")
            .commit()
    }

    private fun onSignedInState(uid: String) {
        isDemoSession = false
        activateSession(uid)
    }

    private fun activateSession(uid: String) {
        isShowingSignedOut = false
        activeUid = uid
        val vmKey = "bep_vm_$uid"
        val vm = ViewModelProvider(
            viewModelStore,
            BepViewModelFactory(application, uid)
        )[vmKey, BepViewModel::class.java]
        activeViewModel = vm

        toastJob?.cancel()
        toastJob = lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.toastEvent.collect { msg ->
                    showMessage(msg)
                }
            }
        }

        currentTab = MainTab.HOME
        switchTab(MainTab.HOME)
    }

    override fun currentViewModel(): BepViewModel? = activeViewModel

    override fun openAccountLogin() {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.fragment_container, LoginFragment(), "ACCOUNT_LOGIN")
            .addToBackStack("ACCOUNT_LOGIN")
            .commit()
        updateBottomBarVisibility()
    }

    override fun signInDemoAccount() {
        isDemoSession = true
        activateSession("demo_admin")
        showMessage(getString(R.string.login_demo_session_message))
    }

    override fun switchTab(tab: MainTab, exploreCommunity: Boolean) {
        if (activeUid == null) return
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        currentTab = tab

        val fragment: Fragment = when (tab) {
            MainTab.HOME -> HomeFragment()
            MainTab.EXPLORE -> ExploreFragment.newInstance(openCommunity = exploreCommunity)
            MainTab.AI_SCAN -> AiScanFragment()
            MainTab.SAVED -> SavedFragment()
            MainTab.PROFILE -> ProfileFragment()
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment, tab.name)
            .commit()

        updateTabHighlight(tab)
        updateBottomBarVisibility()
    }

    override fun openConfirmIngredients() {
        pushStackFragment(ConfirmIngredientsFragment(), "CONFIRM")
    }

    override fun openAiSuggestions() {
        pushStackFragment(AiSuggestionsFragment(), "SUGGESTIONS")
    }

    override fun openRecipeDetail(recipe: UserRecipe) {
        activeViewModel?.selectRecipe(recipe)
        pushStackFragment(RecipeDetailFragment(), "DETAIL")
    }

    override fun openLiveCooking() {
        pushStackFragment(LiveCookingFragment(), "LIVE_COOKING")
    }

    override fun openCreateRecipe() {
        pushStackFragment(CreateRecipeFragment(), "CREATE_RECIPE")
    }

    override fun openNotifications() {
        pushStackFragment(NotificationsFragment(), "NOTIFICATIONS")
    }

    override fun popBack() {
        supportFragmentManager.popBackStack()
    }

    override fun showMessage(message: String) {
        if (message.isBlank()) return
        Snackbar.make(binding.rootCoordinator, message, Snackbar.LENGTH_SHORT).show()
    }

    private fun pushStackFragment(fragment: Fragment, tag: String) {
        if (activeUid == null) return
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(R.id.fragment_container, fragment, tag)
            .addToBackStack(tag)
            .commit()
    }

    private fun updateBottomBarVisibility() {
        val isAuthenticated = activeUid != null
        val isRootTab = supportFragmentManager.backStackEntryCount == 0
        binding.bottomNavContainer.visibility =
            if (isAuthenticated && isRootTab) View.VISIBLE else View.GONE
        val bottomInset = ViewCompat.getRootWindowInsets(binding.root)
            ?.getInsets(WindowInsetsCompat.Type.systemBars())?.bottom ?: 0
        updateContainerBottomMargin(bottomInset)
    }

    private fun updateTabHighlight(tab: MainTab) {
        val activeColor = ContextCompat.getColor(this, R.color.primary)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_secondary)

        binding.ivNavHome.setColorFilter(if (tab == MainTab.HOME) activeColor else inactiveColor)
        binding.tvNavHome.setTextColor(if (tab == MainTab.HOME) activeColor else inactiveColor)

        binding.ivNavExplore.setColorFilter(if (tab == MainTab.EXPLORE) activeColor else inactiveColor)
        binding.tvNavExplore.setTextColor(if (tab == MainTab.EXPLORE) activeColor else inactiveColor)

        binding.ivNavSaved.setColorFilter(if (tab == MainTab.SAVED) activeColor else inactiveColor)
        binding.tvNavSaved.setTextColor(if (tab == MainTab.SAVED) activeColor else inactiveColor)

        binding.ivNavProfile.setColorFilter(if (tab == MainTab.PROFILE) activeColor else inactiveColor)
        binding.tvNavProfile.setTextColor(if (tab == MainTab.PROFILE) activeColor else inactiveColor)
    }
}

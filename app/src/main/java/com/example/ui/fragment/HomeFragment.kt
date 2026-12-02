package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.model.UiState
import com.example.data.repository.CatalogData
import com.example.databinding.FragmentHomeBinding
import com.example.ui.adapter.FeaturedRecipeAdapter
import com.example.ui.adapter.GridRecipeAdapter
import com.example.ui.navigation.AppNavigator
import com.example.ui.navigation.MainTab
import com.example.util.ImageLoaderHelper
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private var selectedCategory: String = "Tất cả"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return
        if (vm.uid == "demo_admin") binding.tvHomeGreeting.text = "Chào Admin!"

        val featuredAdapter = FeaturedRecipeAdapter(
            onRecipeClick = { navigator.openRecipeDetail(it) },
            onFavoriteClick = { vm.toggleFavorite(it) }
        )
        val pantryAdapter = GridRecipeAdapter(
            onRecipeClick = { navigator.openRecipeDetail(it) },
            onFavoriteClick = { vm.toggleFavorite(it) }
        )

        binding.rvFeaturedRecipes.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = featuredAdapter
        }
        binding.rvPantryRecipes.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = pantryAdapter
        }

        // Populate category chips
        binding.chipGroupHomeCategories.removeAllViews()
        CatalogData.featuredCategories.forEachIndexed { idx, cat ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = cat
                isCheckable = true
                isChecked = idx == 0
                setOnClickListener {
                    selectedCategory = cat
                    val list = vm.allRecipes.value
                    featuredAdapter.submitList(filterByCategory(list, selectedCategory))
                }
            }
            binding.chipGroupHomeCategories.addView(chip)
        }

        binding.cardSearchBar.setOnClickListener { navigator.switchTab(MainTab.EXPLORE) }
        binding.btnQuickCamera.setOnClickListener { navigator.switchTab(MainTab.AI_SCAN) }
        binding.btnHeroScan.setOnClickListener { navigator.switchTab(MainTab.AI_SCAN) }
        binding.tvSeeAllFeatured.setOnClickListener { navigator.switchTab(MainTab.EXPLORE) }
        binding.btnNotifications.setOnClickListener { navigator.openNotifications() }
        binding.ivHomeAvatar.setOnClickListener { navigator.switchTab(MainTab.PROFILE) }
        binding.cardFeaturedCooksnap.setOnClickListener {
            navigator.switchTab(MainTab.EXPLORE, exploreCommunity = true)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.profileState.collect { state ->
                        val profile = (state as? UiState.Success)?.data
                        if (profile != null) {
                            binding.tvHomeGreeting.text = "Chào ${profile.displayName}!"
                        }
                    }
                }
                launch {
                    vm.allRecipes.collect { recipes ->
                        featuredAdapter.submitList(filterByCategory(recipes, selectedCategory))
                        pantryAdapter.submitList(recipes.sortedByDescending { it.matchPercent }.take(4))
                    }
                }
                launch {
                    vm.pantryState.collect { state ->
                        val count = (state as? UiState.Success)?.data?.count { it.selected && !it.pantryItem } ?: 0
                        binding.tvPantryCountPill.text = "$count nguyên liệu sẵn"
                    }
                }
                launch {
                    vm.unreadNotificationsCount.collect { unread ->
                        binding.tvUnreadBadge.visibility = if (unread > 0) View.VISIBLE else View.GONE
                        binding.tvUnreadBadge.text = unread.toString()
                    }
                }
                launch {
                    vm.communityPostsState.collect { state ->
                        val post = (state as? UiState.Success)?.data?.firstOrNull()
                        if (post != null) {
                            ImageLoaderHelper.loadRecipeImage(binding.ivHomeCooksnap, post.imageKey)
                            binding.tvHomeCooksnapAuthor.text = "${post.authorName} • ${post.hashtag}"
                            binding.tvHomeCooksnapCaption.text = post.caption
                        }
                    }
                }
            }
        }
    }

    private fun filterByCategory(
        recipes: List<com.example.data.model.UserRecipe>,
        category: String
    ): List<com.example.data.model.UserRecipe> {
        return when (category) {
            "Tất cả" -> recipes
            "Dưới 20 phút" -> recipes.filter { it.totalMinutes <= 20 || it.category == "Dưới 20 phút" }
            else -> recipes.filter {
                it.category.equals(category, ignoreCase = true) ||
                    it.tags.any { t -> t.equals(category, ignoreCase = true) }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

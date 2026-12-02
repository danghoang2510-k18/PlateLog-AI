package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.R
import com.example.data.model.UiState
import com.example.data.repository.CatalogData
import com.example.databinding.FragmentExploreBinding
import com.example.ui.adapter.CommunityPostAdapter
import com.example.ui.adapter.GridRecipeAdapter
import com.example.ui.navigation.AppNavigator
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class ExploreFragment : Fragment() {

    companion object {
        private const val ARG_COMMUNITY = "arg_community"
        fun newInstance(openCommunity: Boolean = false): ExploreFragment {
            return ExploreFragment().apply {
                arguments = Bundle().apply { putBoolean(ARG_COMMUNITY, openCommunity) }
            }
        }
    }

    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!

    private var isCommunityMode = false
    private var selectedCategory = "Tất cả"
    private var searchQuery = ""

    private lateinit var recipeAdapter: GridRecipeAdapter
    private lateinit var postAdapter: CommunityPostAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExploreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        isCommunityMode = arguments?.getBoolean(ARG_COMMUNITY, false) ?: false

        recipeAdapter = GridRecipeAdapter(
            onRecipeClick = { navigator.openRecipeDetail(it) },
            onFavoriteClick = { vm.toggleFavorite(it) }
        )
        postAdapter = CommunityPostAdapter(
            onLikeClick = { vm.toggleCommunityLike(it) },
            onBookmarkClick = { vm.toggleCommunityBookmark(it) },
            onRecipeClick = { post ->
                val recipe = vm.selectRecipeById(post.recipeId)
                if (recipe != null) {
                    navigator.openRecipeDetail(recipe)
                } else {
                    navigator.showMessage("Món '${post.recipeTitle}' chưa có chi tiết.")
                }
            }
        )

        binding.chipGroupExploreFilters.removeAllViews()
        CatalogData.featuredCategories.forEachIndexed { idx, cat ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = cat
                isCheckable = true
                isChecked = idx == 0
                setOnClickListener {
                    selectedCategory = cat
                    refreshSearchResults(vm)
                }
            }
            binding.chipGroupExploreFilters.addView(chip)
        }

        binding.etExploreSearch.doAfterTextChanged { text ->
            searchQuery = text?.toString().orEmpty()
            refreshSearchResults(vm)
        }

        binding.switchPantryOnly.setOnCheckedChangeListener { _, checked ->
            vm.setExplorePantryOnly(checked)
            refreshSearchResults(vm)
        }

        binding.btnModeSearch.setOnClickListener {
            isCommunityMode = false
            applyModeUi(vm)
        }
        binding.btnModeCommunity.setOnClickListener {
            isCommunityMode = true
            applyModeUi(vm)
        }

        binding.fabCreateRecipe.setOnClickListener { navigator.openCreateRecipe() }
        binding.btnShareCooksnap.setOnClickListener { showShareCooksnapDialog(vm) }

        applyModeUi(vm)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.allRecipes.collect {
                        if (!isCommunityMode) refreshSearchResults(vm)
                    }
                }
                launch {
                    vm.communityPostsState.collect { state ->
                        val posts = (state as? UiState.Success)?.data.orEmpty()
                        if (isCommunityMode) postAdapter.submitList(posts)
                    }
                }
            }
        }
    }

    fun setCommunityMode(community: Boolean) {
        isCommunityMode = community
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return
        if (_binding != null) applyModeUi(vm)
    }

    private fun applyModeUi(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        if (isCommunityMode) {
            binding.btnModeCommunity.setBackgroundColor(ContextCompat.getColor(ctx, R.color.primary_container))
            binding.btnModeCommunity.setTextColor(ContextCompat.getColor(ctx, R.color.white))
            binding.btnModeSearch.setBackgroundColor(ContextCompat.getColor(ctx, android.R.color.transparent))
            binding.btnModeSearch.setTextColor(ContextCompat.getColor(ctx, R.color.primary))

            binding.llSearchControls.visibility = View.GONE
            binding.llCommunityControls.visibility = View.VISIBLE
            binding.rvExplore.layoutManager = LinearLayoutManager(ctx)
            binding.rvExplore.adapter = postAdapter
            val posts = (vm.communityPostsState.value as? UiState.Success)?.data.orEmpty()
            postAdapter.submitList(posts)
        } else {
            binding.btnModeSearch.setBackgroundColor(ContextCompat.getColor(ctx, R.color.primary_container))
            binding.btnModeSearch.setTextColor(ContextCompat.getColor(ctx, R.color.white))
            binding.btnModeCommunity.setBackgroundColor(ContextCompat.getColor(ctx, android.R.color.transparent))
            binding.btnModeCommunity.setTextColor(ContextCompat.getColor(ctx, R.color.primary))

            binding.llSearchControls.visibility = View.VISIBLE
            binding.llCommunityControls.visibility = View.GONE
            binding.rvExplore.layoutManager = GridLayoutManager(ctx, 2)
            binding.rvExplore.adapter = recipeAdapter
            refreshSearchResults(vm)
        }
    }

    private fun refreshSearchResults(vm: com.example.ui.viewmodel.BepViewModel) {
        val pantryItems = (vm.pantryState.value as? UiState.Success)?.data
            ?.filter { it.selected && !it.pantryItem }
            ?.map { it.name.lowercase() }
            .orEmpty()
        val pantryOnly = vm.exploreFilterPantryOnly.value
        val q = searchQuery.trim().lowercase()

        val filtered = vm.allRecipes.value.filter { recipe ->
            val matchesQuery = q.isEmpty() ||
                recipe.title.lowercase().contains(q) ||
                recipe.ingredients.any { it.name.lowercase().contains(q) } ||
                recipe.tags.any { it.lowercase().contains(q) }

            val matchesCat = when (selectedCategory) {
                "Tất cả" -> true
                "Dưới 20 phút" -> recipe.totalMinutes <= 20 || recipe.category == "Dưới 20 phút"
                else -> recipe.category.equals(selectedCategory, ignoreCase = true) ||
                    recipe.tags.any { it.equals(selectedCategory, ignoreCase = true) }
            }

            val matchesPantry = !pantryOnly || pantryItems.isEmpty() ||
                recipe.ingredients.any { ing ->
                    pantryItems.any { p -> ing.name.lowercase().contains(p) || p.contains(ing.name.lowercase()) }
                }

            matchesQuery && matchesCat && matchesPantry
        }
        recipeAdapter.submitList(filtered)
    }

    private fun showShareCooksnapDialog(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etDish = EditText(ctx).apply { hint = "Tên món bạn vừa nấu (vd: Thịt kho tàu)" }
        val etCaption = EditText(ctx).apply { hint = "Chia sẻ cảm nhận với cộng đồng..." }
        container.addView(etDish)
        container.addView(etCaption)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Chia sẻ Cooksnap #BuaCom20Phut")
            .setView(container)
            .setPositiveButton("Đăng bài") { _, _ ->
                val caption = etCaption.text.toString().trim()
                if (caption.isNotEmpty()) {
                    vm.createCommunityPost(caption, etDish.text.toString().trim())
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

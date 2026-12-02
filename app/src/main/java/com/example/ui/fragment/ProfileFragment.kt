package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.credentials.CredentialManager
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.model.UiState
import com.example.databinding.FragmentProfileBinding
import com.example.ui.adapter.CollectionAdapter
import com.example.ui.adapter.GridRecipeAdapter
import com.example.ui.navigation.AppNavigator
import com.example.ui.navigation.MainTab
import com.example.util.AuthHelper
import com.example.util.ImageLoaderHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private var activeTab = 0 // 0 = My recipes, 1 = Collections, 2 = Saved

    private lateinit var recipeAdapter: GridRecipeAdapter
    private lateinit var collectionAdapter: CollectionAdapter
    private lateinit var credentialManager: CredentialManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return
        credentialManager = CredentialManager.create(requireContext())

        recipeAdapter = GridRecipeAdapter(
            onRecipeClick = { navigator.openRecipeDetail(it) },
            onFavoriteClick = { vm.toggleFavorite(it) }
        )
        collectionAdapter = CollectionAdapter {
            navigator.switchTab(MainTab.SAVED)
        }

        binding.btnProfileNotifications.setOnClickListener { navigator.openNotifications() }
        binding.btnProfileCreateRecipe.setOnClickListener { navigator.openCreateRecipe() }
        binding.btnEditProfile.setOnClickListener { showEditProfileDialog(vm) }
        binding.btnSignOut.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn muốn đăng xuất khỏi tài khoản BếpAI?")
                .setPositiveButton("Đăng xuất") { _, _ ->
                    AuthHelper.signOut(
                        credentialManager = credentialManager,
                        scope = viewLifecycleOwner.lifecycleScope
                    )
                }
                .setNegativeButton("Ở lại", null)
                .show()
        }

        binding.tabProfile.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                activeTab = tab.position
                refreshTab(vm)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })

        refreshTab(vm)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.profileState.collect { state ->
                        val p = (state as? UiState.Success)?.data ?: return@collect
                        binding.tvProfileName.text = p.displayName
                        binding.tvProfileLevel.text = p.levelTitle
                        binding.tvProfileBio.text = p.bio.ifBlank { "Yêu bếp Việt mỗi ngày" }
                        binding.tvStatRecipes.text = p.recipesCount.toString()
                        binding.tvStatCooksnaps.text = p.cooksnapsCount.toString()
                        binding.tvStatScans.text = p.aiScansCount.toString()
                        if (p.avatarUrl.isNotBlank()) {
                            ImageLoaderHelper.loadRecipeImage(binding.ivProfileAvatar, p.avatarUrl)
                        }
                    }
                }
                launch {
                    vm.allRecipes.collect { if (activeTab != 1) refreshTab(vm) }
                }
                launch {
                    vm.collectionsState.collect { if (activeTab == 1) refreshTab(vm) }
                }
            }
        }
    }

    private fun refreshTab(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        when (activeTab) {
            0 -> {
                val mine = vm.allRecipes.value.filter { it.source == "user" }
                    .ifEmpty { vm.allRecipes.value.take(2) }
                binding.rvProfileItems.layoutManager = GridLayoutManager(ctx, 2)
                binding.rvProfileItems.adapter = recipeAdapter
                recipeAdapter.submitList(mine)
            }
            1 -> {
                val cols = (vm.collectionsState.value as? UiState.Success)?.data.orEmpty()
                binding.rvProfileItems.layoutManager = LinearLayoutManager(ctx)
                binding.rvProfileItems.adapter = collectionAdapter
                collectionAdapter.submitList(cols)
            }
            2 -> {
                val saved = vm.allRecipes.value.filter { it.favorite }
                binding.rvProfileItems.layoutManager = GridLayoutManager(ctx, 2)
                binding.rvProfileItems.adapter = recipeAdapter
                recipeAdapter.submitList(saved)
            }
        }
    }

    private fun showEditProfileDialog(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        val profile = (vm.profileState.value as? UiState.Success)?.data
        val ll = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etName = EditText(ctx).apply {
            hint = "Tên hiển thị"
            setText(profile?.displayName.orEmpty())
        }
        val etBio = EditText(ctx).apply {
            hint = "Giới thiệu ngắn"
            setText(profile?.bio.orEmpty())
        }
        ll.addView(etName)
        ll.addView(etBio)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Chỉnh sửa hồ sơ")
            .setView(ll)
            .setPositiveButton("Lưu") { _, _ ->
                vm.updateProfile(etName.text.toString(), etBio.text.toString())
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

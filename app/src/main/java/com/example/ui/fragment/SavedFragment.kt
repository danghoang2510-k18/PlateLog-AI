package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.model.UiState
import com.example.databinding.FragmentSavedBinding
import com.example.ui.adapter.CollectionAdapter
import com.example.ui.adapter.GridRecipeAdapter
import com.example.ui.adapter.ShoppingItemAdapter
import com.example.ui.navigation.AppNavigator
import com.example.ui.navigation.MainTab
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class SavedFragment : Fragment() {

    private var _binding: FragmentSavedBinding? = null
    private val binding get() = _binding!!

    private var activeTab = 0 // 0 = Saved Recipes, 1 = Collections, 2 = Shopping List

    private lateinit var recipeAdapter: GridRecipeAdapter
    private lateinit var collectionAdapter: CollectionAdapter
    private lateinit var shoppingAdapter: ShoppingItemAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        recipeAdapter = GridRecipeAdapter(
            onRecipeClick = { navigator.openRecipeDetail(it) },
            onFavoriteClick = { vm.toggleFavorite(it) }
        )
        collectionAdapter = CollectionAdapter { col ->
            navigator.showMessage("${col.title} (${col.recipeCount} công thức)")
            navigator.switchTab(MainTab.EXPLORE)
        }
        shoppingAdapter = ShoppingItemAdapter(
            onToggleChecked = { vm.toggleShoppingChecked(it) },
            onDelete = { vm.deleteShoppingItem(it) }
        )

        binding.tabSaved.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                activeTab = tab.position
                refreshCurrentTab(vm)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })

        binding.btnSavedAction.setOnClickListener {
            when (activeTab) {
                1 -> showCreateCollectionDialog(vm)
                2 -> showAddShoppingDialog(vm)
                else -> navigator.openCreateRecipe()
            }
        }

        refreshCurrentTab(vm)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.allRecipes.collect { if (activeTab == 0) refreshCurrentTab(vm) }
                }
                launch {
                    vm.collectionsState.collect { if (activeTab == 1) refreshCurrentTab(vm) }
                }
                launch {
                    vm.shoppingListState.collect { if (activeTab == 2) refreshCurrentTab(vm) }
                }
            }
        }
    }

    private fun refreshCurrentTab(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        when (activeTab) {
            0 -> {
                binding.btnSavedAction.text = "+ Viết công thức"
                val favs = vm.allRecipes.value.filter { it.favorite }
                binding.rvSaved.layoutManager = GridLayoutManager(ctx, 2)
                binding.rvSaved.adapter = recipeAdapter
                recipeAdapter.submitList(favs)
                showEmpty(favs.isEmpty(), "Chưa có công thức yêu thích.\nNhấn tim trên món bạn thích để lưu vào đây!")
            }
            1 -> {
                binding.btnSavedAction.text = "+ Bộ sưu tập"
                val cols = (vm.collectionsState.value as? UiState.Success)?.data.orEmpty()
                binding.rvSaved.layoutManager = LinearLayoutManager(ctx)
                binding.rvSaved.adapter = collectionAdapter
                collectionAdapter.submitList(cols)
                showEmpty(cols.isEmpty(), "Chưa có bộ sưu tập nào.")
            }
            2 -> {
                binding.btnSavedAction.text = "+ Cần mua"
                val items = (vm.shoppingListState.value as? UiState.Success)?.data.orEmpty()
                binding.rvSaved.layoutManager = LinearLayoutManager(ctx)
                binding.rvSaved.adapter = shoppingAdapter
                shoppingAdapter.submitList(items)
                showEmpty(items.isEmpty(), "Danh sách đi chợ trống.\nBạn có thể thêm nguyên liệu thiếu từ chi tiết công thức!")
            }
        }
    }

    private fun showEmpty(empty: Boolean, msg: String) {
        binding.llSavedEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        binding.tvSavedEmptyMsg.text = msg
    }

    private fun showCreateCollectionDialog(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        val ll = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etTitle = EditText(ctx).apply { hint = "Tên bộ sưu tập (vd: Món chay ngày rằm)" }
        val etSub = EditText(ctx).apply { hint = "Mô tả ngắn" }
        ll.addView(etTitle)
        ll.addView(etSub)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Tạo bộ sưu tập mới")
            .setView(ll)
            .setPositiveButton("Tạo") { _, _ ->
                vm.createCollection(etTitle.text.toString(), etSub.text.toString())
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showAddShoppingDialog(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        val ll = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etName = EditText(ctx).apply { hint = "Tên nguyên liệu cần mua" }
        val etAmt = EditText(ctx).apply { hint = "Số lượng (vd: 500g)" }
        ll.addView(etName)
        ll.addView(etAmt)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Thêm vào danh sách đi chợ")
            .setView(ll)
            .setPositiveButton("Thêm") { _, _ ->
                vm.addShoppingItemManual(etName.text.toString(), etAmt.text.toString())
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

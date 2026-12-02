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
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.model.UiState
import com.example.data.repository.CatalogData
import com.example.databinding.FragmentConfirmIngredientsBinding
import com.example.ui.adapter.PantryIngredientAdapter
import com.example.ui.navigation.AppNavigator
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class ConfirmIngredientsFragment : Fragment() {

    private var _binding: FragmentConfirmIngredientsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentConfirmIngredientsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        val adapter = PantryIngredientAdapter(
            onToggleSelected = { vm.togglePantryItemSelection(it) },
            onDelete = { vm.deletePantryItem(it) }
        )

        binding.rvConfirmIngredients.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        binding.btnBack.setOnClickListener { navigator.popBack() }
        binding.btnAddIngredientDialog.setOnClickListener { showAddIngredientDialog(vm) }

        // Pantry Spices multi-select chips
        binding.chipGroupSpices.removeAllViews()
        val selectedSpices = vm.selectedSpices.value
        CatalogData.pantryStapleSpices.forEach { spice ->
            val chip = Chip(requireContext()).apply {
                text = spice
                isCheckable = true
                isChecked = selectedSpices.contains(spice)
                setOnClickListener { vm.toggleSpice(spice) }
            }
            binding.chipGroupSpices.addView(chip)
        }

        // Cooking Style single-select chips
        binding.chipGroupStyles.removeAllViews()
        val currentStyle = vm.selectedTasteFilter.value
        CatalogData.cookingStyleFilters.forEach { style ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = style
                isCheckable = true
                isChecked = style == currentStyle
                setOnClickListener { vm.setTasteFilter(style) }
            }
            binding.chipGroupStyles.addView(chip)
        }

        binding.btnGenerateRecipes.setOnClickListener {
            vm.generateAiSuggestions {
                if (isAdded) navigator.openAiSuggestions()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.scannedBitmap.collect { bmp ->
                        if (bmp != null) {
                            binding.ivConfirmThumb.setImageBitmap(bmp)
                        }
                    }
                }
                launch {
                    vm.pantryState.collect { state ->
                        val items = (state as? UiState.Success)?.data
                            ?.filter { !it.pantryItem }
                            .orEmpty()
                        adapter.submitList(items)
                        val selectedCount = items.count { it.selected }
                        binding.tvConfirmCount.text =
                            "Đã chọn $selectedCount/${items.size} nguyên liệu tươi cho gợi ý AI"
                    }
                }
                launch {
                    vm.aiSuggestionsState.collect { state ->
                        val loading = state is UiState.Loading
                        binding.progressGeneratingRecipes.visibility =
                            if (loading) View.VISIBLE else View.GONE
                        binding.btnGenerateRecipes.isEnabled = !loading
                        binding.btnGenerateRecipes.text = if (loading) {
                            "BếpAI đang sáng tạo thực đơn..."
                        } else {
                            getString(com.example.R.string.confirm_cta)
                        }
                    }
                }
            }
        }
    }

    private fun showAddIngredientDialog(vm: com.example.ui.viewmodel.BepViewModel) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etName = EditText(ctx).apply { hint = "Tên nguyên liệu (vd: Sườn non)" }
        val etQty = EditText(ctx).apply { hint = "Định lượng (vd: 350g)" }
        container.addView(etName)
        container.addView(etQty)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Thêm nguyên liệu")
            .setView(container)
            .setPositiveButton("Thêm") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isNotEmpty()) {
                    vm.addManualIngredient(name, etQty.text.toString().trim())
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

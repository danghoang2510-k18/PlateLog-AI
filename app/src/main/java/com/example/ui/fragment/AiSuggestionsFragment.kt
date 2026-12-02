package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.data.model.UiState
import com.example.databinding.DialogChefChatBinding
import com.example.databinding.FragmentAiSuggestionsBinding
import com.example.ui.adapter.AiSuggestionAdapter
import com.example.ui.adapter.ChefChatAdapter
import com.example.ui.navigation.AppNavigator
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class AiSuggestionsFragment : Fragment() {

    private var _binding: FragmentAiSuggestionsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAiSuggestionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        val adapter = AiSuggestionAdapter(
            onDetailClick = { recipe -> navigator.openRecipeDetail(recipe) },
            onCookClick = { recipe ->
                vm.selectRecipe(recipe)
                navigator.openLiveCooking()
            },
            onFavoriteClick = { recipe -> vm.toggleFavorite(recipe) }
        )

        binding.rvAiSuggestions.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        binding.btnBack.setOnClickListener { navigator.popBack() }
        binding.btnOpenChefChat.setOnClickListener { showChefChatSheet(vm) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.aiSuggestionsState.collect { state ->
                        if (state is UiState.Success) {
                            adapter.submitList(state.data)
                            binding.tvSuggestionsSummary.text =
                                "BếpAI đã gợi ý ${state.data.size} món theo phong cách '${vm.selectedTasteFilter.value}'"
                        } else if (state is UiState.Error) {
                            binding.tvSuggestionsSummary.text = state.message
                        }
                    }
                }
            }
        }
    }

    private fun showChefChatSheet(vm: com.example.ui.viewmodel.BepViewModel) {
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = DialogChefChatBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        val chatAdapter = ChefChatAdapter()
        sheetBinding.rvChefChat.apply {
            layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
            adapter = chatAdapter
        }

        sheetBinding.btnSendChat.setOnClickListener {
            val text = sheetBinding.etChefChatInput.text?.toString().orEmpty().trim()
            if (text.isNotEmpty()) {
                sheetBinding.etChefChatInput.text?.clear()
                vm.sendChefChatMessage(text)
            }
        }

        val job = viewLifecycleOwner.lifecycleScope.launch {
            launch {
                vm.chefChatMessages.collect { messages ->
                    chatAdapter.submitList(messages) {
                        if (messages.isNotEmpty()) {
                            sheetBinding.rvChefChat.scrollToPosition(messages.size - 1)
                        }
                    }
                }
            }
            launch {
                vm.isChatStreaming.collect { streaming ->
                    sheetBinding.btnSendChat.isEnabled = !streaming
                }
            }
        }

        dialog.setOnDismissListener { job.cancel() }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

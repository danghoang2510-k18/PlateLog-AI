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
import com.example.databinding.FragmentNotificationsBinding
import com.example.ui.adapter.NotificationAdapter
import com.example.ui.navigation.AppNavigator
import com.example.ui.navigation.MainTab
import kotlinx.coroutines.launch

class NotificationsFragment : Fragment() {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private var selectedCategory: String = "all"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNotificationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        val adapter = NotificationAdapter { notif ->
            vm.markNotificationRead(notif)
            when (notif.targetType) {
                "ai_scan" -> {
                    navigator.popBack()
                    navigator.switchTab(MainTab.AI_SCAN)
                }
                "community" -> {
                    navigator.popBack()
                    navigator.switchTab(MainTab.EXPLORE, exploreCommunity = true)
                }
                "recipe" -> {
                    val found = vm.selectRecipeById(notif.targetId)
                    if (found != null) navigator.openRecipeDetail(found)
                }
            }
        }

        binding.rvNotifications.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        binding.btnBack.setOnClickListener { navigator.popBack() }
        binding.btnMarkAllRead.setOnClickListener { vm.markAllNotificationsRead() }

        binding.chipGroupNotifications.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedCategory = when (checkedIds.firstOrNull()) {
                binding.chipNotifAi.id -> "ai"
                binding.chipNotifCommunity.id -> "community"
                binding.chipNotifChallenge.id -> "challenge"
                else -> "all"
            }
            val list = (vm.notificationsState.value as? UiState.Success)?.data.orEmpty()
            adapter.submitList(filterList(list))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.notificationsState.collect { state ->
                    val list = (state as? UiState.Success)?.data.orEmpty()
                    adapter.submitList(filterList(list))
                }
            }
        }
    }

    private fun filterList(
        list: List<com.example.data.model.AppNotification>
    ): List<com.example.data.model.AppNotification> {
        return if (selectedCategory == "all") list else list.filter { it.category == selectedCategory }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

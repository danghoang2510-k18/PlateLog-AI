package com.example.ui.fragment

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.model.UiState
import com.example.data.repository.CatalogData
import com.example.databinding.FragmentAiScanBinding
import com.example.ui.navigation.AppNavigator
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class AiScanFragment : Fragment() {

    private var _binding: FragmentAiScanBinding? = null
    private val binding get() = _binding!!

    private val cameraPreviewLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            triggerAiAnalysis(bitmap)
        }
    }

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeUriBitmap(uri)?.let { bmp -> triggerAiAnalysis(bmp) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAiScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        binding.btnTakePhoto.setOnClickListener {
            cameraPreviewLauncher.launch(null)
        }
        binding.btnPickGallery.setOnClickListener {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        binding.btnAddManual.setOnClickListener {
            val text = binding.etManualIngredient.text?.toString().orEmpty().trim()
            if (text.isNotEmpty()) {
                vm.addManualIngredient(text, "1 phần")
                binding.etManualIngredient.text?.clear()
            }
        }

        binding.chipGroupQuickIngredients.removeAllViews()
        CatalogData.quickScanIngredients.forEach { name ->
            val chip = Chip(requireContext()).apply {
                text = "+ $name"
                setOnClickListener {
                    vm.addManualIngredient(name, "Vừa đủ")
                }
            }
            binding.chipGroupQuickIngredients.addView(chip)
        }

        binding.btnConfirmIngredients.setOnClickListener {
            navigator.openConfirmIngredients()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.scannedBitmap.collect { bmp ->
                        if (bmp != null) {
                            binding.ivScanPreview.setImageBitmap(bmp)
                            binding.ivScanPreview.visibility = View.VISIBLE
                            binding.llScanPlaceholder.visibility = View.GONE
                        }
                    }
                }
                launch {
                    vm.aiScanState.collect { state ->
                        val isLoading = state is UiState.Loading
                        binding.scanLoadingOverlay.visibility = if (isLoading) View.VISIBLE else View.GONE
                        binding.btnTakePhoto.isEnabled = !isLoading
                        binding.btnPickGallery.isEnabled = !isLoading
                        binding.btnConfirmIngredients.isEnabled = !isLoading
                        if (state is UiState.Error) {
                            binding.tvScanError.text = state.message
                            binding.tvScanError.visibility = View.VISIBLE
                        } else {
                            binding.tvScanError.visibility = View.GONE
                        }
                    }
                }
                launch {
                    vm.pantryState.collect { state ->
                        val items = (state as? UiState.Success)?.data
                            ?.filter { !it.pantryItem }
                            .orEmpty()
                        binding.tvPantrySummaryTitle.text =
                            "Tủ lạnh hiện có ${items.size} nguyên liệu sẵn sàng"
                        binding.tvPantrySummaryList.text = if (items.isEmpty()) {
                            "Chưa có nguyên liệu nào. Hãy chụp ảnh hoặc chạm nhanh bên trên."
                        } else {
                            items.take(8).joinToString(", ") { it.name }
                        }
                    }
                }
            }
        }
    }

    private fun triggerAiAnalysis(bitmap: Bitmap) {
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return
        binding.ivScanPreview.setImageBitmap(bitmap)
        binding.ivScanPreview.visibility = View.VISIBLE
        binding.llScanPlaceholder.visibility = View.GONE
        vm.analyzeFridgePhoto(bitmap) {
            if (isAdded) navigator.openConfirmIngredients()
        }
    }

    private fun decodeUriBitmap(uri: Uri): Bitmap? {
        return try {
            val resolver = requireContext().contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(resolver, uri)
            }
        } catch (e: Exception) {
            (activity as? AppNavigator)?.showMessage("Không đọc được ảnh đã chọn.")
            null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

package com.example.ui.fragment

import android.os.Bundle
import android.os.CountDownTimer
import android.speech.tts.TextToSpeech
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.fragment.app.Fragment
import com.example.R
import com.example.data.model.RecipeStep
import com.example.data.model.UserRecipe
import com.example.databinding.FragmentLiveCookingBinding
import com.example.ui.navigation.AppNavigator
import com.example.util.ImageLoaderHelper
import java.util.Locale

class LiveCookingFragment : Fragment(), TextToSpeech.OnInitListener {

    private var _binding: FragmentLiveCookingBinding? = null
    private val binding get() = _binding!!

    private var recipe: UserRecipe? = null
    private var steps: List<RecipeStep> = emptyList()
    private var currentStepIndex = 0

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var keepScreenOn = true

    private var timer: CountDownTimer? = null
    private var timerRunning = false
    private var totalSeconds = 180
    private var remainingSeconds = 180

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLiveCookingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val navigator = activity as? AppNavigator ?: return
        val vm = navigator.currentViewModel() ?: return

        tts = TextToSpeech(requireContext(), this)
        applyKeepScreenOn(true)

        recipe = vm.selectedRecipe.value
        steps = recipe?.steps.orEmpty().ifEmpty {
            listOf(
                RecipeStep(1, "Sơ chế nguyên liệu", "Chuẩn bị đầy đủ nguyên liệu đã chọn.", 180, "Không bật lửa", "Cắt thái đều tay để chín đồng đều."),
                RecipeStep(2, "Chế biến chính", "Thực hiện nấu theo hướng dẫn và nêm nếm vừa ăn.", 300, "Lửa vừa", "Giữ lửa ổn định.")
            )
        }

        binding.tvLiveRecipeTitle.text = recipe?.title ?: getString(R.string.live_title)
        ImageLoaderHelper.loadRecipeImage(binding.ivLiveStepPhoto, recipe?.imageKey)

        binding.btnBack.setOnClickListener { navigator.popBack() }

        binding.btnKeepScreenOn.setOnClickListener {
            keepScreenOn = !keepScreenOn
            applyKeepScreenOn(keepScreenOn)
            binding.btnKeepScreenOn.text = if (keepScreenOn) "Đang sáng" else "Sáng màn hình"
        }

        binding.btnReadStep.setOnClickListener {
            speakCurrentStep()
        }

        binding.btnTimerToggle.setOnClickListener {
            if (timerRunning) pauseTimer() else startTimer()
        }

        binding.btnTimerPlus30s.setOnClickListener { addTimerSeconds(30) }
        binding.btnTimerPlus1m.setOnClickListener { addTimerSeconds(60) }

        binding.btnPrevStep.setOnClickListener {
            if (currentStepIndex > 0) {
                currentStepIndex--
                renderStep()
            }
        }

        binding.btnNextStep.setOnClickListener {
            if (currentStepIndex < steps.lastIndex) {
                currentStepIndex++
                renderStep()
            } else {
                navigator.showMessage("Chúc mừng! Bạn đã hoàn thành món ${recipe?.title.orEmpty()} 🎉")
                navigator.popBack()
            }
        }

        renderStep()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val viResult = tts?.setLanguage(Locale.forLanguageTag("vi-VN"))
            ttsReady = viResult != TextToSpeech.LANG_MISSING_DATA &&
                viResult != TextToSpeech.LANG_NOT_SUPPORTED
            if (!ttsReady) {
                tts?.language = Locale.getDefault()
                ttsReady = true
            }
        }
    }

    private fun renderStep() {
        stopTimer()
        val step = steps[currentStepIndex]
        val stepNum = currentStepIndex + 1
        val total = steps.size

        binding.tvLiveStepCounter.text = "Bước $stepNum / $total"
        binding.progressLiveSteps.progress = ((stepNum.toFloat() / total) * 100).toInt()
        binding.tvLiveHeatLevel.text = step.heatLevel.ifBlank { "Lửa vừa" }
        binding.tvLiveStepTitle.text = "Bước $stepNum: ${step.title.ifBlank { "Thực hiện" }}"
        binding.tvLiveInstruction.text = step.instruction

        if (step.tip.isNotBlank()) {
            binding.llLiveTipBox.visibility = View.VISIBLE
            binding.tvLiveTip.text = "Mẹo BếpAI: ${step.tip}"
        } else {
            binding.llLiveTipBox.visibility = View.GONE
        }

        totalSeconds = step.durationSeconds.coerceAtLeast(30)
        remainingSeconds = totalSeconds
        updateTimerDisplay()

        binding.btnPrevStep.isEnabled = currentStepIndex > 0
        binding.btnNextStep.text = if (currentStepIndex == steps.lastIndex) {
            getString(R.string.live_finish)
        } else {
            getString(R.string.live_next)
        }
    }

    private fun startTimer() {
        if (remainingSeconds <= 0) remainingSeconds = totalSeconds
        timerRunning = true
        binding.btnTimerToggle.text = "Tạm dừng"
        binding.btnTimerToggle.setIconResource(R.drawable.ic_pause)

        timer = object : CountDownTimer(remainingSeconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                remainingSeconds = (millisUntilFinished / 1000L).toInt()
                if (_binding != null) updateTimerDisplay()
            }

            override fun onFinish() {
                remainingSeconds = 0
                timerRunning = false
                if (_binding != null) {
                    updateTimerDisplay()
                    binding.btnTimerToggle.text = "Bắt đầu lại"
                    binding.btnTimerToggle.setIconResource(R.drawable.ic_play)
                    (activity as? AppNavigator)?.showMessage("Hết giờ bước ${currentStepIndex + 1}!")
                }
            }
        }.start()
    }

    private fun pauseTimer() {
        timer?.cancel()
        timerRunning = false
        binding.btnTimerToggle.text = "Tiếp tục"
        binding.btnTimerToggle.setIconResource(R.drawable.ic_play)
    }

    private fun stopTimer() {
        timer?.cancel()
        timerRunning = false
        binding.btnTimerToggle.text = "Bắt đầu"
        binding.btnTimerToggle.setIconResource(R.drawable.ic_play)
    }

    private fun addTimerSeconds(delta: Int) {
        val wasRunning = timerRunning
        if (wasRunning) timer?.cancel()
        remainingSeconds += delta
        totalSeconds = maxOf(totalSeconds, remainingSeconds)
        updateTimerDisplay()
        if (wasRunning) startTimer()
    }

    private fun updateTimerDisplay() {
        val mins = remainingSeconds / 60
        val secs = remainingSeconds % 60
        binding.tvTimerDisplay.text = String.format("%02d:%02d", mins, secs)
        val pct = if (totalSeconds > 0) ((remainingSeconds.toFloat() / totalSeconds) * 100).toInt() else 0
        binding.progressTimer.progress = pct.coerceIn(0, 100)
    }

    private fun speakCurrentStep() {
        val step = steps.getOrNull(currentStepIndex) ?: return
        val script = "Bước ${currentStepIndex + 1}. ${step.title}. ${step.instruction}"
        if (ttsReady) {
            tts?.speak(script, TextToSpeech.QUEUE_FLUSH, null, "step_$currentStepIndex")
        } else {
            (activity as? AppNavigator)?.showMessage("Đang đọc: ${step.title}")
        }
    }

    private fun applyKeepScreenOn(enable: Boolean) {
        val window = activity?.window ?: return
        if (enable) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onDestroyView() {
        timer?.cancel()
        tts?.stop()
        tts?.shutdown()
        applyKeepScreenOn(false)
        super.onDestroyView()
        _binding = null
    }
}

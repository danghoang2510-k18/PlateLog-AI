package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.R
import com.example.databinding.FragmentLoginBinding
import com.example.ui.navigation.AppNavigator

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnLoginBack.setOnClickListener {
            (activity as? AppNavigator)?.popBack()
        }
        binding.btnLoginSubmit.setOnClickListener {
            val username = binding.etUsername.text?.toString()?.trim().orEmpty()
            val password = binding.etPassword.text?.toString().orEmpty()
            binding.tvLoginError.visibility = View.GONE
            binding.tilUsername.error = null
            binding.tilPassword.error = null

            when {
                username.isEmpty() || password.isEmpty() -> {
                    binding.tvLoginError.setText(R.string.login_empty_fields)
                    binding.tvLoginError.visibility = View.VISIBLE
                }
                username == DEMO_USERNAME && password == DEMO_PASSWORD -> {
                    (activity as? AppNavigator)?.signInDemoAccount()
                }
                else -> {
                    binding.tvLoginError.setText(R.string.login_invalid_credentials)
                    binding.tvLoginError.visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val DEMO_USERNAME = "admin"
        const val DEMO_PASSWORD = "admin"
    }
}

package com.example.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.credentials.CredentialManager
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.databinding.FragmentAuthBinding
import com.example.util.AuthHelper

class AuthFragment : Fragment() {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    private lateinit var credentialManager: CredentialManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        credentialManager = CredentialManager.create(requireContext())

        binding.btnAccountSignIn.setOnClickListener {
            (activity as? com.example.ui.navigation.AppNavigator)?.openAccountLogin()
        }

        binding.btnGoogleSignIn.setOnClickListener {
            setLoading(true)
            binding.tvAuthError.visibility = View.GONE
            AuthHelper.onGoogleSignInClicked(
                activity = requireActivity(),
                credentialManager = credentialManager,
                scope = viewLifecycleOwner.lifecycleScope,
                onAuthSuccess = {
                    if (_binding != null) setLoading(false)
                },
                onAuthError = { msg ->
                    if (_binding != null) {
                        setLoading(false)
                        binding.tvAuthError.text = msg
                        binding.tvAuthError.visibility = View.VISIBLE
                    }
                },
                onAuthCancelled = {
                    if (_binding != null) setLoading(false)
                }
            )
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnGoogleSignIn.isEnabled = !loading
        binding.progressAuth.visibility = if (loading) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

package com.example.util

import android.widget.ImageView
import androidx.annotation.DrawableRes
import coil.load
import com.example.R

object ImageLoaderHelper {

    @DrawableRes
    fun drawableForKey(key: String?): Int {
        return when (key?.trim()?.lowercase()) {
            "thit_kho_tau" -> R.drawable.img_thit_kho_tau_1795795941874
            "canh_chua" -> R.drawable.img_canh_chua_1795795942758
            "trung_ca_chua" -> R.drawable.img_trung_ca_chua_1795795943134
            "thit_xao_ca_rot" -> R.drawable.img_thit_xao_ca_rot_1795795944304
            "banh_xeo_rau_muong" -> R.drawable.img_banh_xeo_rau_muong
            "mam_com_ca_kho" -> R.drawable.img_mam_com_ca_kho
            else -> R.drawable.img_mam_com_ca_kho
        }
    }

    fun loadRecipeImage(imageView: ImageView, imageKey: String?) {
        val raw = imageKey?.trim().orEmpty()
        if (raw.startsWith("http://") || raw.startsWith("https://") ||
            raw.startsWith("content://") || raw.startsWith("file://")
        ) {
            imageView.load(raw) {
                crossfade(true)
                placeholder(R.drawable.img_mam_com_ca_kho)
                error(R.drawable.img_mam_com_ca_kho)
            }
        } else {
            imageView.load(drawableForKey(raw)) {
                crossfade(true)
            }
        }
    }
}

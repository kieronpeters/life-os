package com.lifeos.hub.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/** Builds a ViewModel with the container wired in, without reflection-based DI. */
@Composable
inline fun <reified VM : ViewModel> lifeOsViewModel(crossinline create: () -> VM): VM =
    viewModel(
        factory = viewModelFactory { initializer { create() } },
    )

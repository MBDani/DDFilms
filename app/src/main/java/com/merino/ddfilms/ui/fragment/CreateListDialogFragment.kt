package com.merino.ddfilms.ui.fragment

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.DialogFragment
import com.merino.ddfilms.ui.components.CreateListModal
import com.merino.ddfilms.ui.theme.CinematicTheme

class CreateListDialogFragment : DialogFragment() {

    private var listener: OnListCreatedListener? = null

    fun interface OnListCreatedListener {
        fun onListCreated(listName: String)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return super.onCreateDialog(savedInstanceState).apply {
            window?.setBackgroundDrawableResource(android.R.color.transparent)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CinematicTheme {
                    CreateListModal(
                        onDismiss = { dismiss() },
                        onCreate = { listName ->
                            listener?.onListCreated(listName)
                            dismiss()
                        }
                    )
                }
            }
        }
    }

    fun setOnListCreatedListener(listener: OnListCreatedListener?) {
        this.listener = listener
    }
}

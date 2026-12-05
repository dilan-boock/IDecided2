package zenn.dilan.idecided.fragments

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import zenn.dilan.idecided.R

class NoteDeleteSheet : DialogFragment() {

    var onConfirm: (() -> Unit)? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, saved: Bundle?): View {
        return inflater.inflate(R.layout.sheet_note_delete, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val confirm = view.findViewById<TextView>(R.id.delOk)
        val cancel = view.findViewById<TextView>(R.id.delCancel)
        confirm.setOnClickListener {
            onConfirm?.invoke()
            dismiss()
        }
        cancel.setOnClickListener { dismiss() }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val d = super.onCreateDialog(savedInstanceState)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.6f)
        }
        return d
    }
}

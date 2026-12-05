package zenn.dilan.idecided.fragments

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import zenn.dilan.idecided.R

class DialogFragmentQuestion : DialogFragment() {

    private var listener: ((String) -> Unit)? = null

    fun setOnQuestionReady(listener: (String) -> Unit) {
        this.listener = listener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = activity ?: throw IllegalStateException("Activity cannot be null")
        val builder = AlertDialog.Builder(ctx, R.style.CustomDialog)
        val layout = layoutInflater.inflate(R.layout.activity_dialog_question, null)

        val input = layout.findViewById<EditText>(R.id.editQuestionInput)
        val start = layout.findViewById<Button>(R.id.questionStart)
        val skip = layout.findViewById<TextView>(R.id.questionSkip)
        val home = layout.findViewById<TextView>(R.id.questionHome)

        builder.setView(layout)
        val dialog = builder.create()

        dialog.setOnShowListener {
            dialog.setCanceledOnTouchOutside(false)
            dialog.setCancelable(false)
            start.setOnClickListener {
                listener?.invoke(input.text.toString().trim())
                dismiss()
            }
            skip.setOnClickListener {
                listener?.invoke("")
                dismiss()
            }
            home.setOnClickListener {
                dismiss()
                context?.let {
                    it.startActivity(android.content.Intent(it, zenn.dilan.idecided.MainActivity::class.java))
                    (it as? android.app.Activity)?.finish()
                }
            }
        }

        val window = dialog.window
        window?.setDimAmount(0.88f)
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setGravity(Gravity.TOP)
        window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        val root = layout.findViewById<android.view.View>(R.id.questionRoot)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }
        return dialog
    }
}

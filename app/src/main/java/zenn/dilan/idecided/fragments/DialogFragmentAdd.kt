package zenn.dilan.idecided.fragments

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import zenn.dilan.idecided.R

class DialogFragmentAdd : DialogFragment() {

    private var listener: DataReceiver? = null

    fun setOnDataReceivedListener(listener: DataReceiver) {
        this.listener = listener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = activity ?: throw IllegalStateException("Activity cannot be null")
        val builder = AlertDialog.Builder(ctx, R.style.CustomDialog)
        val layout = layoutInflater.inflate(R.layout.activity_dialog_add, null)

        val input = layout.findViewById<EditText>(R.id.editAdd)
        val mess = layout.findViewById<TextView>(R.id.textR)
        val rating = layout.findViewById<RatingBar>(R.id.ratingbar)
        val close = layout.findViewById<TextView>(R.id.close_dialog)
        val add = layout.findViewById<Button>(R.id.positiv_but)

        rating.setOnRatingBarChangeListener { _, value, _ ->
            mess.text = "${getString(R.string.textIn3)} ${value.toInt()}"
        }

        builder.setView(layout)
        val dialog = builder.create()
        dialog.setOnShowListener {
            close.setOnClickListener { dismiss() }
            dialog.setCanceledOnTouchOutside(false)
        }
        dialog.window?.setDimAmount(0.85f)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED)
        dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setGravity(Gravity.BOTTOM)

        input.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                Handler(Looper.getMainLooper()).postDelayed({
                    dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
                    dialog.window?.setGravity(Gravity.BOTTOM)
                }, 250)
            }
        }
        add.setOnClickListener {
            val text = input.text.toString().trim()
            val value = rating.rating
            when {
                text.isEmpty() -> {
                    input.error = getString(R.string.errorF2)
                    input.requestFocus()
                    Handler(Looper.getMainLooper()).postDelayed({ input.error = null }, 2000)
                }
                value == 0f -> {
                    Toast.makeText(ctx, getString(R.string.errorF1), Toast.LENGTH_SHORT).show()
                }
                else -> {
                    listener?.onDataReceived(text, value)
                    dismiss()
                }
            }
        }
        return dialog
    }
}

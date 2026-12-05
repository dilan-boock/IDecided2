package zenn.dilan.idecided.fragments

import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import zenn.dilan.idecided.R
import zenn.dilan.idecided.model.Db
import zenn.dilan.idecided.model.Entry
import zenn.dilan.idecided.model.Tools

class DialogFragmentInfo : DialogFragment() {

    private var savedListener: (() -> Unit)? = null

    fun setOnSaved(listener: () -> Unit) {
        savedListener = listener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = activity ?: throw IllegalStateException("Activity cannot be null")
        val builder = AlertDialog.Builder(ctx, R.style.CustomDialog)
        val args = arguments ?: Bundle()

        val layout = layoutInflater.inflate(R.layout.activity_dialog_info, null)
        val textTitle = layout.findViewById<TextView>(R.id.textTitle)
        val textTitlePlain = layout.findViewById<TextView>(R.id.textTitlePlain)
        val textKicker = layout.findViewById<TextView>(R.id.textKicker)
        val cardRow = layout.findViewById<View>(R.id.cardRow)
        val textMessage = layout.findViewById<TextView>(R.id.textMessage)
        val button = layout.findViewById<Button>(R.id.saveButton)
        val image = layout.findViewById<ImageView>(R.id.image_Dialog)
        val overlay = layout.findViewById<ImageView>(R.id.imageOverlay)
        val saveBox = layout.findViewById<View>(R.id.saveBox)
        val saveHint = layout.findViewById<TextView>(R.id.saveHint)

        val tool = args.getString("tool")
        val title = args.getString("title")
        val body = args.getString("body")
        val imageRes = args.getInt("imageRes", 0)
        val cardIndex = args.getInt("cardIndex", 0)
        val score = args.getInt("score", 0)
        val counter = args.getInt("counter", 0)
        val reversed = args.getBoolean("reversed", false)

        if (tool != null) {
            textMessage.text = body ?: ""
            button.setText(R.string.save)
            if (imageRes != 0) {
                cardRow.visibility = View.VISIBLE
                textTitle.text = title ?: ""
                textKicker.text = if (tool == Tools.TOOL_DAY_CARD) {
                    getString(R.string.app_name) + " · " + getString(R.string.card_of_day)
                } else {
                    getString(R.string.app_name)
                }
                setCardImages(ctx, image, overlay, imageRes, reversed)
                overlay.setOnClickListener { hideOverlay(overlay) }
            } else {
                cardRow.visibility = View.GONE
                textTitlePlain.visibility = View.VISIBLE
                textTitlePlain.text = title ?: ""
            }
            if (tool == Tools.TOOL_DAY_CARD || tool == Tools.TOOL_DAY_LUCK) {
                saveBox.visibility = View.GONE
            }
        } else {
            val buttonId = args.getInt("buttonId", 0)
            cardRow.visibility = View.GONE
            textTitlePlain.visibility = View.VISIBLE
            textTitlePlain.text = labelFor(buttonId)
            textMessage.text = infoFor(ctx, buttonId)
            button.setText(R.string.infoOut1)
            saveBox.visibility = View.GONE
        }

        cardRow.setOnClickListener { showOverlay(overlay.parent as View) }
        image.setOnClickListener { showOverlay(overlay.parent as View) }
        (overlay.parent as View).setOnClickListener { hideOverlay(overlay.parent as View) }
        image.setOnLongClickListener {
            showOverlay(overlay.parent as View)
            true
        }

        builder.setView(layout)
        val dialog = builder.create()
        dialog.setOnKeyListener { d, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                val holder = layout.findViewById<View>(R.id.overlayHolder)
                if (holder.visibility == View.VISIBLE) {
                    hideOverlay(holder)
                    true
                } else {
                    dismiss()
                    true
                }
            } else false
        }
        val alreadySaved = if (tool == Tools.TOOL_DAY_CARD) {
            zenn.dilan.idecided.model.Daily.savedCard(ctx) != null
        } else false
        dialog.setOnShowListener {
            if (alreadySaved) {
                button.isEnabled = false
                button.alpha = 0.45f
                button.text = getString(R.string.day_card_already_saved)
            } else {
                button.setOnClickListener { saveResult(ctx) }
            }
            tool?.let { zenn.dilan.idecided.model.Achievements.trackShown(ctx, it) }
            dialog.setCanceledOnTouchOutside(true)
            dialog.setCancelable(true)
        }
        dialog.window?.setDimAmount(0.85f)
        val dialogWindow = dialog.window
        dialogWindow?.setFlags(0, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT
        )
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setGravity(Gravity.BOTTOM)
        val sheet = layout.findViewById<View>(R.id.sheetContent)
        (sheet as? zenn.dilan.idecided.widget.SwipeDownSheet)?.onDismiss = { dismiss() }
        return dialog
    }

    private fun saveResult(ctx: android.content.Context) {
        val tool = arguments?.getString("tool") ?: return
        val id = Db.get(ctx).insert(
            Entry(
                id = 0,
                tool = tool,
                title = arguments?.getString("title") ?: "",
                body = arguments?.getString("body") ?: "",
                createdAt = System.currentTimeMillis(),
                score = arguments?.getInt("score", 0) ?: 0,
                counter = arguments?.getInt("counter", 0) ?: 0,
                cardIndex = arguments?.getInt("cardIndex", 0) ?: 0,
                reversed = arguments?.getBoolean("reversed", false) ?: false
            )
        )
        zenn.dilan.idecided.model.Achievements.trackSaved(ctx, tool)
        val host = if (ctx is android.app.Activity) ctx else activity
        val decor = dialog?.window?.decorView as? android.view.ViewGroup
        if (host is android.app.Activity) {
            zenn.dilan.idecided.AwardBanner.check(host, decor)
        }
        zenn.dilan.idecided.Prefs.counterSet(ctx, "last_entry", id.toInt())
        savedListener?.invoke()
        dismiss()
    }
    private fun setCardImages(ctx: Context, thumb: ImageView, overlay: ImageView, res: Int, reversed: Boolean) {
        val drawable = cardDrawable(ctx, res, reversed)
        thumb.setImageDrawable(drawable)
        overlay.setImageDrawable(cardDrawable(ctx, res, reversed))
    }

    private fun cardDrawable(ctx: Context, res: Int, reversed: Boolean): android.graphics.drawable.Drawable? {
        val src = BitmapFactory.decodeResource(ctx.resources, res) ?: return ContextCompat.getDrawable(ctx, res)
        val bitmap = if (reversed) {
            val m = android.graphics.Matrix().apply { preScale(1f, -1f) }
            android.graphics.Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, false)
        } else {
            src
        }
        val d = android.graphics.drawable.BitmapDrawable(ctx.resources, bitmap)
        d.setFilterBitmap(true)
        return d
    }

    private fun showOverlay(holder: View) {
        if (holder.visibility == View.VISIBLE) return
        val card = holder.findViewById<ImageView>(R.id.imageOverlay) ?: return
        holder.visibility = View.VISIBLE
        holder.alpha = 0f
        card.scaleX = 0.6f
        card.scaleY = 0.6f
        card.translationY = (120 * resources.displayMetrics.density)
        holder.animate().alpha(1f).setDuration(260).start()
        card.animate()
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration(260)
            .start()
    }

    private fun hideOverlay(holder: View) {
        val card = holder.findViewById<ImageView>(R.id.imageOverlay) ?: return
        card.animate().cancel()
        holder.animate().cancel()
        card.scaleX = 0.6f
        card.scaleY = 0.6f
        card.translationY = (120 * resources.displayMetrics.density)
        holder.alpha = 0f
        holder.visibility = View.GONE
    }

    private fun labelFor(id: Int): String = when (id) {
        R.id.info_quadrat -> getString(R.string.but1)
        R.id.info_list -> getString(R.string.but2)
        R.id.info_money -> getString(R.string.but3)
        R.id.info_fortuna -> getString(R.string.but4)
        R.id.info_taro -> getString(R.string.but5)
        R.id.info_dnd -> getString(R.string.but6)
        else -> getString(R.string.but7)
    }

    private fun infoFor(ctx: android.content.Context, id: Int): String = when (id) {
        R.id.info_quadrat -> ctx.getString(R.string.infoMenu1)
        R.id.info_list -> ctx.getString(R.string.infoMenu2)
        R.id.info_money -> ctx.getString(R.string.infoMenu3)
        R.id.info_fortuna -> ctx.getString(R.string.infoMenu4)
        R.id.info_taro -> ctx.getString(R.string.infoMenu5)
        R.id.info_dnd -> ctx.getString(R.string.infoMenu6)
        else -> ctx.getString(R.string.about_text)
    }
}

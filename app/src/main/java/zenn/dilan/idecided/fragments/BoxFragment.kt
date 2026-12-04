package zenn.dilan.idecided.fragments

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import zenn.dilan.idecided.R
import zenn.dilan.idecided.model.Tools

class BoxFragment : Fragment(), DataReceiver {
    private var textTitle: String? = null
    private var image: String? = null
    private var dataList = mutableListOf<Pair<String?, Float?>>()
    private lateinit var viewModel: SharedViewModel

    override fun onDataReceived(inputText: String, ratingValue: Float) {
        when {
            textTitle == getString(R.string.listH1) -> viewModel.dataListPlus.add(Pair(inputText, ratingValue))
            textTitle == getString(R.string.listH2) -> viewModel.dataListMinus.add(Pair(inputText, ratingValue))
            textTitle == getString(R.string.quH1) -> viewModel.dataQuadratPlus1.add(Pair(inputText, ratingValue))
            textTitle == getString(R.string.quH2) -> viewModel.dataQuadratMinus1.add(Pair(inputText, ratingValue))
            textTitle == getString(R.string.quH3) -> viewModel.dataQuadratMinus2.add(Pair(inputText, ratingValue))
            textTitle == getString(R.string.quH4) -> viewModel.dataQuadratPlus2.add(Pair(inputText, ratingValue))
        }
        dataList = currentList()
        updateMessage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(requireActivity()).get(SharedViewModel::class.java)
        arguments?.let {
            textTitle = it.getString("textTittle")
            image = it.getString("image")
        }
        dataList = currentList()
    }

    private fun currentList(): MutableList<Pair<String?, Float?>> = when (textTitle) {
        getString(R.string.listH1) -> viewModel.dataListPlus
        getString(R.string.listH2) -> viewModel.dataListMinus
        getString(R.string.quH1) -> viewModel.dataQuadratPlus1
        getString(R.string.quH2) -> viewModel.dataQuadratMinus1
        getString(R.string.quH3) -> viewModel.dataQuadratMinus2
        getString(R.string.quH4) -> viewModel.dataQuadratPlus2
        else -> mutableListOf()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_box, container, false)
        view.findViewById<TextView>(R.id.listTittle).text = textTitle
        view.findViewById<ImageButton>(R.id.btn_add).setOnClickListener { onbutAddClick() }
        bindQuestion(view)
        return view
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.btn_result).setOnClickListener { onbutResClick() }
        updateMessage()
    }

    fun bindQuestion(root: View) {
        val questionView = root.findViewById<TextView>(R.id.textQuestion)
        val question = questionText().trim()
        if (question.isEmpty()) {
            questionView.visibility = View.GONE
        } else {
            questionView.visibility = View.VISIBLE
            questionView.text = question
        }
    }

    private fun questionText(): String = when (image) {
        "list" -> viewModel.listQuestion
        else -> viewModel.quadratQuestion
    }

    private fun saveQuestion(value: String) {
        when (image) {
            "list" -> viewModel.listQuestion = value
            else -> viewModel.quadratQuestion = value
        }
    }
    private fun resetAll() {
        viewModel.dataListPlus.clear()
        viewModel.dataListMinus.clear()
        viewModel.dataQuadratPlus1.clear()
        viewModel.dataQuadratMinus1.clear()
        viewModel.dataQuadratMinus2.clear()
        viewModel.dataQuadratPlus2.clear()
        viewModel.listQuestion = ""
        viewModel.quadratQuestion = ""
        dataList = currentList()
        activity?.recreate()
    }

    private fun onbutAddClick() {
        val fragment = DialogFragmentAdd()
        fragment.setOnDataReceivedListener(this)
        fragment.show(parentFragmentManager, "addFragment")
    }

    private fun updateMessage() {
        val root = view ?: return
        val list = root.findViewById<LinearLayout>(R.id.fray_lay) ?: return
        val empty = root.findViewById<ImageView>(R.id.imageViewList) ?: return
        val result = root.findViewById<ImageView>(R.id.image_result) ?: return
        val resultBox = root.findViewById<View>(R.id.btn_result)
        list.removeAllViews()

        val listsReady = if (image == "list") {
            viewModel.dataListPlus.isNotEmpty() && viewModel.dataListMinus.isNotEmpty()
        } else {
            viewModel.dataQuadratPlus1.isNotEmpty() && viewModel.dataQuadratPlus2.isNotEmpty() &&
                viewModel.dataQuadratMinus1.isNotEmpty() && viewModel.dataQuadratMinus2.isNotEmpty()
        }
        result.setImageResource(if (listsReady) R.drawable.result_activ else R.drawable.result_passiv)
        resultBox?.background = ContextCompat.getDrawable(
            requireContext(),
            if (listsReady) R.drawable.result_ready_bg else R.drawable.dashed_box
        )

        if (dataList.isEmpty()) {
            empty.visibility = View.VISIBLE
            empty.setImageResource(if (image == "list") R.drawable.croco_null else R.drawable.cat_null)
            return
        }
        empty.visibility = View.GONE

        val d = resources.displayMetrics.density
        dataList.forEach { data ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (9 * d).toInt(), 0, (9 * d).toInt())
            }
            row.addView(TextView(context).apply {
                text = data.first
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.ink_dim))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(context).apply {
                text = "×${data.second?.toInt()}"
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.gold_soft))
                typeface = ResourcesCompat.getFont(context, R.font.rosarium)
                setPadding((8 * d).toInt(), 0, (8 * d).toInt(), 0)
            })
            row.addView(ImageView(context).apply {
                setImageResource(R.drawable.delete_add)
                setPadding((6 * d).toInt(), 0, 0, 0)
                setOnClickListener {
                    dataList.remove(data)
                    updateMessage()
                }
            }, LinearLayout.LayoutParams((30 * d).toInt(), (30 * d).toInt()))

            list.addView(row)
            list.addView(View(context).apply {
                setBackgroundColor(ContextCompat.getColor(context, R.color.panel2))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))
        }
    }

    private fun onbutResClick() {
        val listsReady = if (image == "list") {
            viewModel.dataListPlus.isNotEmpty() && viewModel.dataListMinus.isNotEmpty()
        } else {
            viewModel.dataQuadratPlus1.isNotEmpty() && viewModel.dataQuadratPlus2.isNotEmpty() &&
                viewModel.dataQuadratMinus1.isNotEmpty() && viewModel.dataQuadratMinus2.isNotEmpty()
        }
        if (!listsReady) {
            Toast.makeText(context, getString(R.string.errorL), Toast.LENGTH_SHORT).show()
            return
        }

        val plus = if (image == "list") {
            viewModel.dataListPlus.mapNotNull { it.second }.sum()
        } else {
            viewModel.dataQuadratPlus1.mapNotNull { it.second }.sum() +
                viewModel.dataQuadratPlus2.mapNotNull { it.second }.sum()
        }
        val minus = if (image == "list") {
            viewModel.dataListMinus.mapNotNull { it.second }.sum()
        } else {
            viewModel.dataQuadratMinus1.mapNotNull { it.second }.sum() +
                viewModel.dataQuadratMinus2.mapNotNull { it.second }.sum()
        }

        val fragment = DialogFragmentInfo()
        fragment.arguments = Bundle().apply {
            putString("tool", if (image == "list") Tools.TOOL_LIST else Tools.TOOL_QUADRAT)
            putString(
                "title",
                questionText().trim().ifEmpty { getString(R.string.result) }
            )
            putString(
                "body",
                when {
                    plus > minus -> getString(R.string.mess2) + "\n\n" + getString(R.string.score_line, plus.toInt(), minus.toInt())
                    plus < minus -> getString(R.string.mess1) + "\n\n" + getString(R.string.score_line, plus.toInt(), minus.toInt())
                    else -> getString(R.string.mess3) + "\n\n" + getString(R.string.score_line, plus.toInt(), minus.toInt())
                }
            )
            putInt("score", plus.toInt())
            putInt("counter", minus.toInt())
        }
        fragment.setOnSaved {
            resetAll()
        }
        fragment.show(parentFragmentManager, "result")
    }
}

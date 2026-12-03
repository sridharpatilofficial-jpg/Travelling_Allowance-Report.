package com.sridhar.travellingallowance

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.os.Bundle
import android.view.View
import android.widget.*
import android.text.InputType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val fields = listOf("Branch Name","District","Contact Person","Bike/Bus","Product Type","Make","Model No.","Problem Reported","Travel KM","Amount","Call Attended Date","Call Closed Date","IS PART REPLACED","Part Replaced/ Consumed","PART CHARGEABLE /AMC","Call type","Status")
    private val karnatakaDistricts = listOf(
        "Bagalkote","Ballari","Belagavi","Bengaluru Rural","Bengaluru Urban","Bidar",
        "Chamarajanagar","Chikkaballapur","Chikkamagaluru","Chitradurga","Dakshina Kannada",
        "Davanagere","Dharwad","Gadag","Hassan","Haveri","Kalaburagi","Kodagu","Kolar",
        "Koppal","Mandya","Mysuru","Raichur","Ramanagara","Shivamogga","Tumakuru",
        "Udupi","Uttara Kannada","Vijayapura","Vijayanagara","Yadgir"
    )
    private val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
    private val prefs by lazy { getSharedPreferences("local_records", MODE_PRIVATE) }
    private val records = mutableListOf<JSONObject>()
    private val inputs = mutableListOf<EditText>()
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private var editing = -1
    private var totalLabel: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = JSONArray(prefs.getString("records","[]"))
        for (i in 0 until saved.length()) records.add(saved.getJSONObject(i))
        showSplashScreen()
    }
    private fun showSplashScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 30, 24, 24)
            setBackgroundColor(0xff082b5e.toInt())
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.app_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0f
        }
        root.addView(logo, LinearLayout.LayoutParams(230.dp(), 230.dp()))
        val title = TextView(this).apply {
            text = "TRAVEL ALLOWANCE REPORT"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt())
            letterSpacing = 0.04f
            alpha = 0f
        }
        root.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 22.dp() })
        val credit = TextView(this).apply {
            text = "Made By SMART PC SOLUTIONS"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xffd8e8ff.toInt())
            alpha = 0f
        }
        root.addView(credit, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18.dp() })
        setContentView(root)
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.72f, 1f),
                ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.72f, 1f),
                ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f)
            )
            duration = 950
            start()
        }
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(title, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(title, View.TRANSLATION_Y, 18f, 0f),
                ObjectAnimator.ofFloat(credit, View.ALPHA, 0f, 1f)
            )
            startDelay = 450
            duration = 800
            start()
        }
        Handler(Looper.getMainLooper()).postDelayed({ showScreen() }, 2300)
    }
    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()

    private fun saveAll() {
        val a=JSONArray(); records.forEach { a.put(it) }
        prefs.edit().putString("records",a.toString()).apply()
    }
    private fun btn(t:String, f:()->Unit)=Button(this).apply { text=t; setOnClickListener { f() } }
    private fun showDatePicker(field: String, input: EditText) {
        val cal = Calendar.getInstance()
        val existing = input.text.toString().trim()
        if (existing.isNotEmpty()) {
            runCatching { cal.time = dateFormat.parse(existing)!! }
        }
        DatePickerDialog(this, { _, year, month, day ->
            cal.set(year, month, day)
            input.setText(dateFormat.format(cal.time))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
            setTitle("Select $field")
            show()
        }
    }
    private fun showScreen() {
        val root=LinearLayout(this).apply { orientation=1; setPadding(24,18,24,18); setBackgroundColor(0xfff3f6f8.toInt()) }
        root.addView(TextView(this).apply { text="Travel Allowance Report"; textSize=24f; setTextColor(0xff123b5d.toInt()) })
        root.addView(TextView(this).apply { text="Offline • Data saved on this phone"; textSize=13f })
        val sc=ScrollView(this); val body=LinearLayout(this).apply { orientation=1 }
        val total=records.sumOf { it.optString("Amount").toDoubleOrNull() ?: 0.0 }
        totalLabel = TextView(this).apply { text="Records: ${records.size}     Total Amount: ${"%.2f".format(total)}"; textSize=16f; setPadding(8,16,8,16) }
        body.addView(totalLabel)
        body.addView(TextView(this).apply { text=if(editing<0) "New entry" else "Edit entry"; textSize=18f })
        inputs.clear()
        fields.forEach { f ->
            body.addView(TextView(this).apply { text=f; textSize=14f; setPadding(0,12,0,2) })
            val e: EditText = when (f) {
                "District" -> AutoCompleteTextView(this).apply {
                    hint = "Select Karnataka district"
                    setAdapter(ArrayAdapter(this@MainActivity, android.R.layout.simple_dropdown_item_1line, karnatakaDistricts))
                    threshold = 1
                    if (editing < 0) setText(prefs.getString("last_district", ""), false)
                }
                "Call Attended Date", "Call Closed Date" -> EditText(this).apply {
                    hint = "Select date (dd-MM-yyyy)"
                    isFocusable = false
                    isClickable = true
                    inputType = InputType.TYPE_NULL
                    setOnClickListener { showDatePicker(f, this) }
                }
                else -> EditText(this).apply {
                    hint=f
                    textSize=15f
                    if(f in listOf("Problem Reported","Part Replaced/ Consumed")) minLines=2
                }
            }
            e.textSize = 15f
            inputs.add(e); body.addView(e)
            if (f == "Amount") {
                e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                e.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val savedTotal = records.sumOf { it.optString("Amount").toDoubleOrNull() ?: 0.0 }
                        val oldAmount = if (editing >= 0) records[editing].optString("Amount").toDoubleOrNull() ?: 0.0 else 0.0
                        val currentAmount = s?.toString()?.toDoubleOrNull() ?: 0.0
                        val runningTotal = savedTotal - oldAmount + currentAmount
                        totalLabel?.text = "Records: ${records.size}     Total Amount: ${"%.2f".format(runningTotal)}"
                    }
                    override fun afterTextChanged(s: android.text.Editable?) {}
                })
            }
        }
        body.addView(btn(if(editing<0) "Save entry" else "Update entry") {
            val o=JSONObject(); fields.forEachIndexed { i,f -> o.put(f,inputs[i].text.toString().trim()) }
            if(o.optString("Branch Name").isBlank()) { inputs[0].error="Required"; return@btn }
            if(editing<0) records.add(o) else records[editing]=o
            val selectedDistrict = o.optString("District")
            if (selectedDistrict.isNotBlank()) prefs.edit().putString("last_district", selectedDistrict).apply()
            editing=-1; saveAll(); showScreen()
        })
        body.addView(btn("Clear form") { editing=-1; showScreen() })
        body.addView(TextView(this).apply { text="Saved entries"; textSize=18f; setPadding(0,18,0,4) })
        search=EditText(this).apply { hint="Search records"; setSingleLine(true) }; body.addView(search)
        list=LinearLayout(this).apply { orientation=1 }; body.addView(list)
        search.addTextChangedListener(object: android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,st:Int,c:Int,a:Int) {}
            override fun onTextChanged(s:CharSequence?,st:Int,b:Int,c:Int) { refresh() }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
        sc.addView(body); root.addView(sc,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root)
        if(editing>=0) fields.forEachIndexed { i,f -> inputs[i].setText(records[editing].optString(f)) }
        refresh()
    }
    private fun refresh() {
        if(!::list.isInitialized) return
        list.removeAllViews()
        val q=if(::search.isInitialized) search.text.toString().lowercase() else ""
        records.forEachIndexed { i,o ->
            if(q.isNotEmpty() && fields.none { o.optString(it).lowercase().contains(q) }) return@forEachIndexed
            val card=LinearLayout(this).apply { orientation=1; setPadding(8,10,8,10); setBackgroundColor(-1) }
            card.addView(TextView(this).apply { text="${i+1}. ${o.optString("Branch Name")} • ${o.optString("District")}"; textSize=16f })
            card.addView(TextView(this).apply { text="Contact: ${o.optString("Contact Person")}   Amount: ${o.optString("Amount")}"; textSize=13f })
            val row=LinearLayout(this).apply { orientation=0 }
            row.addView(btn("Edit") { editing=i; showScreen() },LinearLayout.LayoutParams(0,-2,1f))
            row.addView(btn("Delete") { AlertDialog.Builder(this@MainActivity).setMessage("Delete this record?").setNegativeButton("Cancel",null).setPositiveButton("Delete") { _,_-> records.removeAt(i); saveAll(); refresh() }.show() },LinearLayout.LayoutParams(0,-2,1f))
            card.addView(row); list.addView(card); list.addView(View(this).apply { setBackgroundColor(0xffdddddd.toInt()) },LinearLayout.LayoutParams(-1,1))
        }
    }
}

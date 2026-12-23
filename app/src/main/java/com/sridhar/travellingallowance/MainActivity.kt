package com.sridhar.travellingallowance

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.net.Uri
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.w3c.dom.Document
import org.w3c.dom.Element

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
    private var exportTemplate: ByteArray? = null
    private val excelColumns = mapOf(0 to 2, 1 to 6, 2 to 7, 3 to 8, 4 to 9, 5 to 10, 6 to 11, 7 to 13, 8 to 14, 9 to 15, 10 to 16, 11 to 18, 12 to 24, 13 to 25, 14 to 26, 15 to 27, 16 to 28)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = JSONArray(prefs.getString("records","[]"))
        for (i in 0 until saved.length()) records.add(saved.getJSONObject(i))
        showLoginScreen()
    }

    // Soft UI login inspired by the supplied reference video.
    // This project is intentionally offline-first and has no authentication server.
    private var loginDark = false
    private var joinMode = false

    private fun softShape(color: Int, radius: Float = 22f, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = (radius * resources.displayMetrics.density)
            if (stroke != null) setStroke(1.dp(), stroke)
        }

    private fun showLoginScreen() {
        val bg = if (loginDark) 0xff171717.toInt() else 0xfff4f0e8.toInt()
        val surface = if (loginDark) 0xff222222.toInt() else 0xfff8f5ef.toInt()
        val textColor = if (loginDark) 0xfff4f0e8.toInt() else 0xff292725.toInt()
        val muted = if (loginDark) 0xffaaa39b.toInt() else 0xff827b73.toInt()
        val accent = 0xffe45b43.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(26.dp(), 26.dp(), 26.dp(), 22.dp())
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "TRAVEL ALLOWANCE"
            textSize = 12f
            letterSpacing = .16f
            setTextColor(muted)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val theme = TextView(this).apply {
            text = if (loginDark) "☀  Light" else "☾  Dark"
            textSize = 13f
            setTextColor(textColor)
            gravity = Gravity.CENTER
            setPadding(16.dp(), 10.dp(), 16.dp(), 10.dp())
            background = softShape(surface, 24f)
            elevation = 5.dp().toFloat()
            setOnClickListener { loginDark = !loginDark; showLoginScreen() }
        }
        top.addView(theme)
        root.addView(top, LinearLayout.LayoutParams(-1, -2))
        val headline = TextView(this).apply {
            text = "The softest login you'll see today"
            textSize = 28f
            setTextColor(accent)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            setLineSpacing(1.dp().toFloat(), 1.02f)
        }
        root.addView(headline, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = 34.dp()
        })
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = softShape(if (loginDark) 0xff202020.toInt() else 0xffe9e4db.toInt(), 30f)
            setPadding(5.dp(), 5.dp(), 5.dp(), 5.dp())
        }
        fun tab(label: String, selected: Boolean, action: () -> Unit): TextView =
            TextView(this).apply {
                text = label
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(if (selected) 0xffffffff.toInt() else muted)
                setPadding(24.dp(), 12.dp(), 24.dp(), 12.dp())
                background = if (selected) softShape(accent, 26f) else null
                setOnClickListener { action() }
            }
        tabs.addView(tab("Sign in", !joinMode) { joinMode = false; showLoginScreen() },
            LinearLayout.LayoutParams(0, -2, 1f))
        tabs.addView(tab("Join", joinMode) { joinMode = true; showLoginScreen() },
            LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(tabs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 26.dp() })

        val emblem = TextView(this).apply {
            text = "◎"
            textSize = 72f
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = softShape(surface, 100f)
            elevation = 10.dp().toFloat()
        }
        root.addView(emblem, LinearLayout.LayoutParams(142.dp(), 142.dp()).apply {
            topMargin = 28.dp()
        })
        val welcome = TextView(this).apply {
            text = if (joinMode) "Create your account" else "Welcome back"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        root.addView(welcome, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 20.dp() })
        val subtitle = TextView(this).apply {
            text = if (joinMode) "A simple way to manage your travel records" else "Your travel records are ready when you are"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 7.dp() })

        fun field(hintText: String, password: Boolean = false): EditText =
            EditText(this).apply {
                hint = hintText
                textSize = 15f
                setTextColor(textColor)
                setHintTextColor(muted)
                setSingleLine(true)
                inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    else if (hintText == "Email address") InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    else InputType.TYPE_CLASS_TEXT
                setPadding(18.dp(), 5.dp(), 18.dp(), 5.dp())
                background = softShape(surface, 18f, if (loginDark) 0xff393939.toInt() else 0xffe6dfd4.toInt())
                elevation = 3.dp().toFloat()
            }
        val email = field("Email address")
        root.addView(email, LinearLayout.LayoutParams(-1, 56.dp()).apply { topMargin = 24.dp() })
        val password = field(if (joinMode) "Create password (visual demo)" else "Password", true)
        root.addView(password, LinearLayout.LayoutParams(-1, 56.dp()).apply { topMargin = 12.dp() })
        if (joinMode) {
            val confirm = field("Confirm password", true)
            root.addView(confirm, LinearLayout.LayoutParams(-1, 56.dp()).apply { topMargin = 12.dp() })
        }
        val continueButton = TextView(this).apply {
            text = "➜"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt())
            background = softShape(accent, 50f)
            elevation = 8.dp().toFloat()
            contentDescription = "Continue offline"
            setOnClickListener {
                if (email.text.isNullOrBlank()) {
                    email.error = "Enter an email address"
                    return@setOnClickListener
                }
                if (password.text.isNullOrBlank()) {
                    password.error = "Enter a password to continue"
                    return@setOnClickListener
                }
                showLoginSuccess()
            }
        }
        root.addView(continueButton, LinearLayout.LayoutParams(66.dp(), 66.dp()).apply {
            gravity = Gravity.CENTER
            topMargin = 22.dp()
        })
        val note = TextView(this).apply {
            text = "Offline app • no account or password is sent or stored"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
        root.addView(note, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp() })
        setContentView(root)
    }

    private fun showLoginSuccess() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28.dp(), 28.dp(), 28.dp(), 28.dp())
            setBackgroundColor(if (loginDark) 0xff171717.toInt() else 0xfff4f0e8.toInt())
        }
        val mark = TextView(this).apply {
            text = "✓"
            textSize = 64f
            gravity = Gravity.CENTER
            setTextColor(0xffffffff.toInt())
            background = softShape(0xffe45b43.toInt(), 100f)
            elevation = 10.dp().toFloat()
        }
        root.addView(mark, LinearLayout.LayoutParams(130.dp(), 130.dp()))
        root.addView(TextView(this).apply {
            text = "You're in!"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(if (loginDark) 0xfff4f0e8.toInt() else 0xff292725.toInt())
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24.dp() })
        root.addView(TextView(this).apply {
            text = "Opening your offline travel allowance workspace…"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(if (loginDark) 0xffaaa39b.toInt() else 0xff827b73.toInt())
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp() })
        setContentView(root)
        Handler(Looper.getMainLooper()).postDelayed({ showSplashScreen() }, 950)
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
        val bike = TextView(this).apply {
            text = "🏍️"
            textSize = 38f
            gravity = Gravity.CENTER
        }
        root.addView(bike, LinearLayout.LayoutParams(-1, 54.dp()))
        ObjectAnimator.ofFloat(bike, View.TRANSLATION_X, -150f, 150f).apply {
            duration = 1500
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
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
            text = "This app was developed by SMART PC SOLUTIONS"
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
        root.addView(btn("Import Excel") { chooseExcelToImport() })
        root.addView(btn("Export Excel (keep original format)") { chooseExcelTemplate() })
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

    private fun chooseExcelToImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        }
        startActivityForResult(intent, 4101)
    }

    private fun chooseExcelTemplate() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        }
        startActivityForResult(intent, 4102)
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            when (requestCode) {
                4101 -> importExcel(uri)
                4102 -> {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    exportTemplate = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    val create = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        putExtra(Intent.EXTRA_TITLE, "Travel_Allowance_Report.xlsx")
                    }
                    startActivityForResult(create, 4103)
                }
                4103 -> {
                    val template = exportTemplate ?: return
                    val result = writeRecordsToTemplate(template)
                    contentResolver.openOutputStream(uri)?.use { it.write(result) }
                    exportTemplate = null
                    Toast.makeText(this, "Excel exported with the selected template format", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) {
            exportTemplate = null
            Toast.makeText(this, "Excel error: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    private data class XlsxParts(val entries: LinkedHashMap<String, ByteArray>, val sheetPath: String, val sharedStrings: List<String>)

    private fun readZip(bytes: ByteArray): LinkedHashMap<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    val out = ByteArrayOutputStream()
                    zip.copyTo(out)
                    entries[entry.name] = out.toByteArray()
                }
                zip.closeEntry()
            }
        }
        return entries
    }

    private fun writeZip(entries: LinkedHashMap<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun xmlBytes(doc: Document): ByteArray {
        val out = ByteArrayOutputStream()
        val transformer = TransformerFactory.newInstance().newTransformer()
        transformer.setOutputProperty("encoding", "UTF-8")
        transformer.setOutputProperty("omit-xml-declaration", "no")
        transformer.transform(DOMSource(doc), StreamResult(out))
        return out.toByteArray()
    }

    private fun elements(parent: org.w3c.dom.Node, localName: String): List<Element> {
        val found = when (parent) {
            is Document -> parent.getElementsByTagNameNS("*", localName)
            is Element -> parent.getElementsByTagNameNS("*", localName)
            else -> return emptyList()
        }
        return (0 until found.length).mapNotNull { found.item(it) as? Element }
    }

    private fun loadXlsx(bytes: ByteArray): XlsxParts {
        val entries = readZip(bytes)
        val workbookDoc = parseXml(entries["xl/workbook.xml"] ?: error("Invalid XLSX: workbook.xml missing"))
        val sheet = elements(workbookDoc, "sheet").firstOrNull { it.getAttribute("name") == "KPL" }
            ?: elements(workbookDoc, "sheet").firstOrNull() ?: error("No worksheet found")
        val relId = sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
        val relsDoc = parseXml(entries["xl/_rels/workbook.xml.rels"] ?: error("Invalid XLSX: workbook relationships missing"))
        val relation = elements(relsDoc, "Relationship").firstOrNull { it.getAttribute("Id") == relId }
            ?: error("Worksheet relationship not found")
        var target = relation.getAttribute("Target").replace("\\", "/")
        if (target.startsWith("/")) target = target.removePrefix("/")
        else if (!target.startsWith("xl/")) target = "xl/$target"
        val parts = mutableListOf<String>()
        target.split("/").forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts.add(part)
            }
        }
        val sheetPath = parts.joinToString("/")
        if (!entries.containsKey(sheetPath)) error("Worksheet XML not found: $sheetPath")
        val shared = entries["xl/sharedStrings.xml"]?.let { data ->
            val doc = parseXml(data)
            elements(doc, "si").map { si -> elements(si, "t").joinToString("") { it.textContent ?: "" } }
        } ?: emptyList()
        return XlsxParts(entries, sheetPath, shared)
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val result = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            result.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return result.toString()
    }

    private fun cellRef(column: Int, row: Int) = columnName(column) + row

    private fun cellColumn(ref: String): Int {
        var value = 0
        ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT).forEach { value = value * 26 + (it - 'A' + 1) }
        return value - 1
    }

    private fun findCell(row: Element, reference: String): Element? =
        elements(row, "c").firstOrNull { it.getAttribute("r") == reference }

    private fun readCellValue(sheetDoc: Document, rowNumber: Int, column: Int, shared: List<String>): String {
        val row = elements(sheetDoc, "row").firstOrNull { it.getAttribute("r") == rowNumber.toString() } ?: return ""
        val cell = findCell(row, cellRef(column, rowNumber)) ?: return ""
        return when (cell.getAttribute("t")) {
            "inlineStr" -> elements(cell, "t").joinToString("") { it.textContent ?: "" }
            "s" -> {
                val index = elements(cell, "v").firstOrNull()?.textContent?.toIntOrNull() ?: -1
                shared.getOrNull(index).orEmpty()
            }
            "b" -> if (elements(cell, "v").firstOrNull()?.textContent == "1") "TRUE" else "FALSE"
            else -> elements(cell, "v").firstOrNull()?.textContent?.trim().orEmpty()
        }
    }

    private fun importExcel(uri: Uri) {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Cannot open Excel file")
        val parts = loadXlsx(bytes)
        val sheetDoc = parseXml(parts.entries[parts.sheetPath]!!)
        val imported = mutableListOf<JSONObject>()
        for (rowNumber in 2..51) {
            val item = JSONObject()
            fields.forEachIndexed { fieldIndex, field ->
                item.put(field, readCellValue(sheetDoc, rowNumber, excelColumns[fieldIndex]!!, parts.sharedStrings))
            }
            if (item.optString("Branch Name").isNotBlank()) imported.add(item)
        }
        records.clear()
        records.addAll(imported)
        saveAll()
        editing = -1
        showScreen()
        Toast.makeText(this, "Imported " + imported.size + " records from Excel", Toast.LENGTH_LONG).show()
    }

    private fun getOrCreateRow(doc: Document, sheetData: Element, rowNumber: Int): Element {
        elements(sheetData, "row").firstOrNull { it.getAttribute("r") == rowNumber.toString() }?.let { return it }
        val row = doc.createElementNS(sheetData.namespaceURI, "row")
        row.setAttribute("r", rowNumber.toString())
        val existing = elements(sheetData, "row").firstOrNull { (it.getAttribute("r").toIntOrNull() ?: Int.MAX_VALUE) > rowNumber }
        if (existing != null) sheetData.insertBefore(row, existing) else sheetData.appendChild(row)
        return row
    }

    private fun getOrCreateCell(doc: Document, row: Element, column: Int, rowNumber: Int, styleRow: Element?): Element {
        val reference = cellRef(column, rowNumber)
        findCell(row, reference)?.let { return it }
        val cell = doc.createElementNS(row.namespaceURI, "c")
        cell.setAttribute("r", reference)
        val style = styleRow?.let { findCell(it, cellRef(column, 2))?.getAttribute("s") }.orEmpty()
        if (style.isNotEmpty()) cell.setAttribute("s", style)
        val before = elements(row, "c").firstOrNull { cellColumn(it.getAttribute("r")) > column }
        if (before != null) row.insertBefore(cell, before) else row.appendChild(cell)
        return cell
    }

    private fun setInlineString(doc: Document, cell: Element, value: String) {
        while (cell.hasChildNodes()) cell.removeChild(cell.firstChild)
        cell.setAttribute("t", "inlineStr")
        if (value.isNotEmpty()) {
            val inline = doc.createElementNS(cell.namespaceURI, "is")
            val textNode = doc.createElementNS(cell.namespaceURI, "t")
            if (value.firstOrNull()?.isWhitespace() == true || value.lastOrNull()?.isWhitespace() == true) {
                textNode.setAttributeNS("http://www.w3.org/XML/1998/namespace", "xml:space", "preserve")
            }
            textNode.appendChild(doc.createTextNode(value))
            inline.appendChild(textNode)
            cell.appendChild(inline)
        }
    }

    private fun writeRecordsToTemplate(template: ByteArray): ByteArray {
        val parts = loadXlsx(template)
        val sheetDoc = parseXml(parts.entries[parts.sheetPath]!!)
        val sheetData = elements(sheetDoc, "sheetData").firstOrNull() ?: error("Worksheet has no sheetData")
        val styleRow = elements(sheetData, "row").firstOrNull { it.getAttribute("r") == "2" }
        for (i in 0 until 50) {
            val rowNumber = i + 2
            val row = getOrCreateRow(sheetDoc, sheetData, rowNumber)
            excelColumns.forEach { (fieldIndex, columnIndex) ->
                val cell = getOrCreateCell(sheetDoc, row, columnIndex, rowNumber, styleRow)
                val value = records.getOrNull(i)?.optString(fields[fieldIndex]).orEmpty()
                setInlineString(sheetDoc, cell, value)
            }
        }
        val totalRowNumber = 52
        val totalRow = getOrCreateRow(sheetDoc, sheetData, totalRowNumber)
        val totalCell = getOrCreateCell(sheetDoc, totalRow, 15, totalRowNumber, styleRow)
        while (totalCell.hasChildNodes()) totalCell.removeChild(totalCell.firstChild)
        totalCell.removeAttribute("t")
        val formula = sheetDoc.createElementNS(totalCell.namespaceURI, "f")
        formula.appendChild(sheetDoc.createTextNode("SUM(P2:P51)"))
        totalCell.appendChild(formula)
        totalCell.appendChild(sheetDoc.createElementNS(totalCell.namespaceURI, "v"))
        parts.entries[parts.sheetPath] = xmlBytes(sheetDoc)
        return writeZip(parts.entries)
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

package com.sridhar.travellingallowance

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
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
    private var useCustomTemplate = false
    private val handler = Handler(Looper.getMainLooper())
    private var draft: List<String>? = null
    private var onProfile = false
    private var splashing = false
    private val historyDir by lazy { File(filesDir, "history").apply { mkdirs() } }
    private val photoFile by lazy { File(filesDir, "profile.jpg") }
    private val accent = 0xff0f766e.toInt()
    private val navy = 0xff082b5e.toInt()
    private val white = 0xffffffff.toInt()
    private val excelColumns = mapOf(0 to 2, 1 to 6, 2 to 7, 3 to 8, 4 to 9, 5 to 10, 6 to 11, 7 to 13, 8 to 14, 9 to 15, 10 to 16, 11 to 18, 12 to 24, 13 to 25, 14 to 26, 15 to 27, 16 to 28)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = JSONArray(prefs.getString("records","[]"))
        for (i in 0 until saved.length()) records.add(saved.getJSONObject(i))
        useCustomTemplate = savedInstanceState?.getBoolean("customTemplate") ?: false
        if (savedInstanceState == null) showSplashScreen() else showScreen()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("customTemplate", useCustomTemplate)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onBackPressed() {
        if (onProfile) showScreen() else super.onBackPressed()
    }

    private fun showSplashScreen() {
        splashing = true
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 30, 24, 24)
            setBackgroundColor(navy)
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.app_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        root.addView(logo, LinearLayout.LayoutParams(230.dp(), 230.dp()))
        val title = TextView(this).apply {
            text = "TRAVEL ALLOWANCE REPORT"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(white)
            letterSpacing = 0.04f
        }
        root.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 22.dp() })
        val credit = TextView(this).apply {
            text = "This app was developed by SMART PC SOLUTIONS"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xffd8e8ff.toInt())
        }
        root.addView(credit, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18.dp() })
        setContentView(root)
        logo.scaleX = 0.92f
        logo.scaleY = 0.92f
        logo.alpha = 0f
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(600).setInterpolator(DecelerateInterpolator(2f)).start()
        fadeUp(title, 200)
        fadeUp(credit, 350)
        handler.postDelayed({ if (splashing) showScreen() }, 1500)
    }

    private fun fadeUp(view: View, delay: Long = 0) {
        view.alpha = 0f
        view.translationY = 16.dp().toFloat()
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(320)
            .setInterpolator(DecelerateInterpolator(2f)).start()
    }

    private fun rounded(fill: Int, stroke: Int = 0, strokeDp: Int = 0, radius: Int = 12) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radius.dp().toFloat()
        if (strokeDp > 0) setStroke(strokeDp.dp(), stroke)
    }

    private fun styleField(field: EditText) {
        field.background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), rounded(white, accent, 2, 8))
            addState(intArrayOf(), rounded(white, 0xff8cc7bf.toInt(), 1, 8))
        }
        field.setTextColor(0xff102a2a.toInt())
        field.setHintTextColor(0xff6b8583.toInt())
        field.setPadding(12.dp(), 10.dp(), 12.dp(), 10.dp())
    }

    private fun totalText(total: Double) = "Records: ${records.size}     Total Amount: ${"%.2f".format(total)}"

    private fun storageKey(column: Int): String =
        excelColumns.entries.firstOrNull { it.value == column }?.let { fields[it.key] } ?: "col_$column"

    private fun toRow(record: JSONObject): Map<Int, String> =
        ExcelIO.dataColumns.associateWith { record.optString(storageKey(it)) }.filterValues { it.isNotEmpty() }

    private fun fromRow(row: Map<Int, String>) = JSONObject().apply { row.forEach { (col, v) -> put(storageKey(col), v) } }

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()

    private fun recordsJson() = JSONArray().also { a -> records.forEach { a.put(it) } }.toString()
    private fun saveAll() {
        prefs.edit().putString("records", recordsJson()).apply()
    }
    private fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        setTextColor(white)
        backgroundTintList = ColorStateList.valueOf(accent)
        setOnClickListener { f() }
        setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.97f).scaleY(0.97f).setStartDelay(0).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(140).start()
            }
            false
        }
    }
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
    private fun showScreen(animate: Boolean = true) {
        splashing = false
        onProfile = false
        val root=LinearLayout(this).apply { orientation=1; setPadding(24,18,24,18); setBackgroundColor(0xfff3f6f8.toInt()); fitsSystemWindows = true }
        root.addView(TextView(this).apply { text="Travel Allowance Report"; textSize=24f; setTextColor(0xff123b5d.toInt()) })
        root.addView(TextView(this).apply { text="Offline • Data saved on this phone"; textSize=13f })
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 8.dp(), 0, 8.dp()) }
        header.addView(avatar(), LinearLayout.LayoutParams(48.dp(), 48.dp()))
        header.addView(btn("Profile") { draft = inputs.map { it.text.toString() }; showProfile() },
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = 12.dp() })
        root.addView(header)
        root.addView(btn("Import Excel") { openDocument(XLSX, 4101) })
        root.addView(btn("Export Excel") { useCustomTemplate = false; createExport() })
        root.addView(btn("Export using my own template") { openDocument(XLSX, 4102) })
        val sc=ScrollView(this); val body=LinearLayout(this).apply { orientation=1 }
        val total=ExcelIO.total(records.map { it.optString("Amount") })
        totalLabel = TextView(this).apply { text=totalText(total); textSize=16f; setPadding(8,16,8,16) }
        body.addView(totalLabel)
        val form = LinearLayout(this).apply {
            orientation = 1
            background = rounded(0xffe0f2ef.toInt(), 0xffb5ddd7.toInt(), 1)
            setPadding(14.dp(), 12.dp(), 14.dp(), 12.dp())
        }
        body.addView(form)
        form.addView(TextView(this).apply { text=if(editing<0) "New entry" else "Edit entry"; textSize=18f; setTextColor(accent) })
        inputs.clear()
        fields.forEach { f ->
            form.addView(TextView(this).apply { text=f; textSize=14f; setTextColor(0xff134e4a.toInt()); setPadding(0,12,0,4) })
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
            styleField(e)
            inputs.add(e); form.addView(e)
            if (f == "Amount") {
                e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                e.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val amounts = records.mapIndexed { i, o -> if (i == editing) "" else o.optString("Amount") }
                        val runningTotal = ExcelIO.total(amounts + s?.toString().orEmpty())
                        totalLabel?.text = totalText(runningTotal)
                    }
                    override fun afterTextChanged(s: android.text.Editable?) {}
                })
            }
        }
        form.addView(btn(if(editing<0) "Save entry" else "Update entry") {
            // Start from the stored record so imported columns that are not on the form are kept.
            val o = if (editing < 0) JSONObject() else JSONObject(records[editing].toString())
            fields.forEachIndexed { i,f -> o.put(f,inputs[i].text.toString().trim()) }
            if(o.optString("Branch Name").isBlank()) { inputs[0].error="Required"; return@btn }
            if(editing<0) records.add(o) else records[editing]=o
            val selectedDistrict = o.optString("District")
            if (selectedDistrict.isNotBlank()) prefs.edit().putString("last_district", selectedDistrict).apply()
            editing=-1; draft=null; saveAll(); showScreen()
        })
        form.addView(btn("Clear form") { editing=-1; draft=null; showScreen() })
        body.addView(TextView(this).apply { text="Saved entries"; textSize=18f; setPadding(0,18,0,4) })
        search=EditText(this).apply { hint="Search records"; setSingleLine(true) }; styleField(search); body.addView(search)
        list=LinearLayout(this).apply { orientation=1 }; body.addView(list)
        search.addTextChangedListener(object: android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,st:Int,c:Int,a:Int) {}
            override fun onTextChanged(s:CharSequence?,st:Int,b:Int,c:Int) { refresh() }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
        sc.addView(body); root.addView(sc,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root)
        val restore = draft
        if (restore != null && restore.size == inputs.size) restore.forEachIndexed { i, v -> inputs[i].setText(v) }
        else if (editing >= 0) fields.forEachIndexed { i, f -> inputs[i].setText(records[editing].optString(f)) }
        draft = null
        refresh(animate)
        if (animate) fadeUp(body)
    }

    private fun openDocument(mime: String, code: Int) {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
        }, code)
    }

    private fun createExport() {
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = XLSX
            putExtra(Intent.EXTRA_TITLE, "Travel_Allowance_Report.xlsx")
        }, 4103)
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun readUri(uri: Uri): ByteArray =
        contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Cannot open file")

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val customTemplate = File(cacheDir, "template.xlsx")
        try {
            when (requestCode) {
                4101 -> importExcel(uri)
                4102 -> {
                    customTemplate.writeBytes(readUri(uri))
                    useCustomTemplate = true
                    createExport()
                }
                4103 -> {
                    val template = if (useCustomTemplate) customTemplate.readBytes()
                        else assets.open("template.xlsx").use { it.readBytes() }
                    val result = ExcelIO.write(template, records.map { toRow(it) })
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(result) } ?: error("Cannot save file")
                    toast("Exported ${records.size} records with Total Amount")
                }
                4104 -> {
                    savePhoto(uri)
                    showProfile()
                }
            }
        } catch (e: Exception) {
            toast("Error: " + e.message)
        }
    }

    private fun importExcel(uri: Uri) {
        val imported = ExcelIO.read(readUri(uri)).map { fromRow(it) }
        if (imported.isEmpty()) {
            toast("No records found in this file. Nothing was changed.")
            return
        }
        fun finish(replace: Boolean) {
            snapshot()
            if (replace) records.clear()
            val existing = records.map { toRow(it) }.toSet()
            val added = if (replace) imported else imported.filter { toRow(it) !in existing }
            records.addAll(added)
            saveAll()
            editing = -1
            draft = null
            showScreen()
            toast("Imported ${added.size} records")
        }
        if (records.isEmpty()) finish(true)
        else AlertDialog.Builder(this)
            .setTitle("Import ${imported.size} records")
            .setMessage("Add them to your ${records.size} saved records, or replace those? A copy of the current data is saved in Profile first.")
            .setPositiveButton("Add") { _, _ -> finish(false) }
            .setNegativeButton("Replace") { _, _ -> finish(true) }
            .setNeutralButton("Cancel", null)
            .show()
    }

    /** Keeps the 20 most recent copies of the records on this phone. */
    private fun snapshot() {
        if (records.isEmpty()) return
        File(historyDir, "${System.currentTimeMillis()}.json").writeText(recordsJson())
        historyDir.listFiles().orEmpty().sortedByDescending { it.name }.drop(20).forEach { it.delete() }
    }

    private fun restore(file: File) {
        try {
            val saved = JSONArray(file.readText())
            val restored = (0 until saved.length()).map { saved.getJSONObject(it) }
            snapshot()
            records.clear()
            records.addAll(restored)
            saveAll()
            editing = -1
            draft = null
            showScreen()
            toast("Restored ${records.size} records")
        } catch (e: Exception) {
            toast("Could not restore: " + e.message)
        }
    }

    private fun savePhoto(uri: Uri) {
        val bytes = readUri(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("This file is not a supported image")
        // Camera photos are often stored sideways with a rotation tag.
        if (Build.VERSION.SDK_INT >= 24) {
            val degrees = when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
        }
        photoFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun avatar() = ImageView(this).apply {
        val photo = if (photoFile.exists()) BitmapFactory.decodeFile(photoFile.path) else null
        if (photo != null) setImageBitmap(photo) else setImageResource(android.R.drawable.ic_menu_myplaces)
        scaleType = ImageView.ScaleType.CENTER_CROP
        setBackgroundColor(0xffcfe7e3.toInt())
        contentDescription = "Profile photo"
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
        }
        clipToOutline = true
    }

    private fun showProfile(animate: Boolean = true) {
        splashing = false
        onProfile = true
        val body = LinearLayout(this).apply { orientation = 1; setPadding(24, 18, 24, 18) }
        body.addView(btn("Back") { showScreen() }, LinearLayout.LayoutParams(-2, -2))
        body.addView(avatar(), LinearLayout.LayoutParams(140.dp(), 140.dp()).apply { gravity = Gravity.CENTER_HORIZONTAL })
        body.addView(btn(if (photoFile.exists()) "Change photo" else "Upload photo") { openDocument("image/*", 4104) })
        if (photoFile.exists()) body.addView(btn("Remove photo") { photoFile.delete(); showProfile(false) })
        val name = EditText(this).apply { hint = "Your name"; setSingleLine(true); setText(prefs.getString("profile_name", "")) }
        styleField(name)
        body.addView(name)
        body.addView(btn("Save name") {
            prefs.edit().putString("profile_name", name.text.toString().trim()).apply()
            toast("Name saved")
        })
        body.addView(TextView(this).apply {
            text = totalText(ExcelIO.total(records.map { it.optString("Amount") }))
            textSize = 16f
            setPadding(0, 18, 0, 8)
        })
        body.addView(TextView(this).apply { text = "Saved old data"; textSize = 18f })
        body.addView(btn("Save a copy of current data") {
            if (records.isEmpty()) toast("There are no records to save") else { snapshot(); showProfile(false) }
        })
        val format = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault())
        historyDir.listFiles().orEmpty().sortedByDescending { it.name }.forEach { file ->
            val count = runCatching { JSONArray(file.readText()).length() }.getOrDefault(0)
            val date = format.format(Date(file.name.substringBefore('.').toLongOrNull() ?: 0L))
            body.addView(btn("$date  ($count records)") {
                AlertDialog.Builder(this)
                    .setMessage("Restore this copy? Your current data is saved as a copy first.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Restore") { _, _ -> restore(file) }
                    .show()
            })
        }
        val scroll = ScrollView(this).apply { setBackgroundColor(0xfff3f6f8.toInt()); fitsSystemWindows = true }
        scroll.addView(body)
        setContentView(scroll)
        if (animate) fadeUp(body)
    }

    private fun refresh(animate: Boolean = false) {
        if(!::list.isInitialized) return
        list.removeAllViews()
        val q=if(::search.isInitialized) search.text.toString().lowercase() else ""
        records.forEachIndexed { i,o ->
            if(q.isNotEmpty() && fields.none { o.optString(it).lowercase().contains(q) }) return@forEachIndexed
            val card=LinearLayout(this).apply { orientation=1; setPadding(16,14,16,14); background=rounded(white) }
            card.addView(TextView(this).apply { text="${i+1}. ${o.optString("Branch Name")} • ${o.optString("District")}"; textSize=16f })
            card.addView(TextView(this).apply { text="Contact: ${o.optString("Contact Person")}   Amount: ${o.optString("Amount")}"; textSize=13f })
            val row=LinearLayout(this).apply { orientation=0 }
            row.addView(btn("Edit") { editing=i; showScreen() },LinearLayout.LayoutParams(0,-2,1f))
            row.addView(btn("Delete") {
                AlertDialog.Builder(this@MainActivity).setMessage("Delete this record?").setNegativeButton("Cancel",null).setPositiveButton("Delete") { _, _ ->
                    card.animate().alpha(0f).translationX(card.width.toFloat()).setStartDelay(0).setDuration(220).withEndAction { delete(o) }.start()
                }.show()
            },LinearLayout.LayoutParams(0,-2,1f))
            card.addView(row); list.addView(card); list.addView(View(this), LinearLayout.LayoutParams(-1, 8.dp()))
            if (animate) fadeUp(card, minOf(i, 6) * 45L)
        }
    }

    private fun delete(record: JSONObject) {
        val index = records.indexOfFirst { it === record }
        if (index < 0) return
        snapshot()
        records.removeAt(index)
        saveAll()
        // Keep the form pointing at the same record after the list shifts.
        draft = if (editing == index) null else inputs.map { it.text.toString() }
        if (editing == index) editing = -1 else if (editing > index) editing--
        showScreen(false)
    }

    private companion object {
        const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }
}

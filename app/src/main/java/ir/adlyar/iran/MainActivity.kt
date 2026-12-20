package ir.adlyar.iran

import android.content.Context
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

private val Navy = Color(0xFF142B49)
private val Teal = Color(0xFF078B8C)
private val PageBg = Color(0xFFF3F6FA)
private val MonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = assets.open("delay.json").bufferedReader().use { it.readText() }
        val scheme = lightColorScheme(
            primary = Teal,
            onPrimary = Color.White,
            secondary = Navy,
            background = PageBg,
            surface = Color.White,
            error = Color(0xFFB3261E)
        )
        setContent {
            MaterialTheme(colorScheme = scheme) {
                AdlyarApp(data)
            }
        }
    }
}

private data class YearIndexes(
    val months: List<BigDecimal?>,
    val average: BigDecimal?
)

private data class Calculation(
    val amount: BigDecimal,
    val damage: BigDecimal,
    val total: BigDecimal,
    val startText: String,
    val endText: String,
    val methodText: String
)

private data class HistoryItem(
    val amount: String,
    val damage: String,
    val total: String,
    val start: String,
    val end: String,
    val method: String
)

private fun parseIndexes(json: String): Map<Int, YearIndexes> {
    val root = JSONObject(json).getJSONObject("years")
    val output = mutableMapOf<Int, YearIndexes>()
    val keys = root.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        val row = root.getJSONObject(key)
        val monthArray = row.optJSONArray("months") ?: JSONArray()
        val months = (0 until 12).map { i ->
            if (i >= monthArray.length() || monthArray.isNull(i)) null
            else BigDecimal(monthArray.get(i).toString())
        }
        val average = if (row.isNull("average") || !row.has("average")) null
        else BigDecimal(row.get("average").toString())
        output[key.toInt()] = YearIndexes(months, average)
    }
    return output
}

private fun latinDigits(value: String): String = buildString {
    value.forEach { ch ->
        append(
            when (ch) {
                in '۰'..'۹' -> (ch.code - '۰'.code + '0'.code).toChar()
                in '٠'..'٩' -> (ch.code - '٠'.code + '0'.code).toChar()
                else -> ch
            }
        )
    }
}

private fun persianDigits(value: String): String = buildString {
    value.forEach { ch ->
        append(if (ch in '0'..'9') (ch.code - '0'.code + '۰'.code).toChar() else ch)
    }
}

private fun digitsOnly(value: String): String =
    latinDigits(value).filter { it.isDigit() }

private fun formatMoneyInput(value: String): String {
    val digits = digitsOnly(value).trimStart('0')
    if (digits.isEmpty()) return ""
    return try {
        DecimalFormat("#,##0").format(BigDecimal(digits))
    } catch (_: Exception) {
        ""
    }
}

private fun moneyText(value: BigDecimal): String =
    persianDigits(DecimalFormat("#,##0").format(value.setScale(0, RoundingMode.HALF_UP)))

private fun loadHistory(context: Context): List<HistoryItem> {
    return try {
        val raw = context.getSharedPreferences("adlyar", Context.MODE_PRIVATE)
            .getString("delay_history", "[]") ?: "[]"
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            HistoryItem(
                amount = item.getString("amount"),
                damage = item.getString("damage"),
                total = item.getString("total"),
                start = item.getString("start"),
                end = item.getString("end"),
                method = item.getString("method")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveHistory(context: Context, items: List<HistoryItem>) {
    val array = JSONArray()
    items.forEach { item ->
        array.put(
            JSONObject()
                .put("amount", item.amount)
                .put("damage", item.damage)
                .put("total", item.total)
                .put("start", item.start)
                .put("end", item.end)
                .put("method", item.method)
        )
    }
    context.getSharedPreferences("adlyar", Context.MODE_PRIVATE)
        .edit().putString("delay_history", array.toString()).apply()
}

@Composable
fun AdlyarApp(json: String) {
    var page by remember { mutableStateOf("home") }
    val context = LocalContext.current
    var history by remember { mutableStateOf(loadHistory(context)) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = PageBg
    ) {
        CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides
                androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
            when (page) {
                "calculator" -> DelayScreen(
                    json = json,
                    onBack = { page = "home" },
                    onSaveHistory = { item ->
                        history = listOf(item) + history
                        saveHistory(context, history)
                    },
                    onPrint = { calculation -> printCalculation(context, calculation) }
                )
                "history" -> HistoryScreen(
                    items = history,
                    onBack = { page = "home" },
                    onDelete = { index ->
                        history = history.toMutableList().also { it.removeAt(index) }
                        saveHistory(context, history)
                    }
                )
                else -> HomeScreen(
                    onCalculator = { page = "calculator" },
                    onHistory = { page = "history" }
                )
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String? = null) {
    Column(
        Modifier.fillMaxWidth()
            .background(Navy)
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Spacer(Modifier.height(5.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HomeScreen(onCalculator: () -> Unit, onHistory: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("عدل‌یار ایران", "ابزارهای محاسبات حقوقی")
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("محاسبات حقوقی", style = MaterialTheme.typography.titleLarge,
                        color = Navy, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("ابزارهای کاربردی برای محاسبه مبالغ و حقوق قانونی",
                        color = Color.DarkGray)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onCalculator, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)) {
                        Text("محاسبه خسارت تأخیر تأدیه")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)) {
                        Text("سوابق محاسبات")
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            listOf("مهریه", "دیه", "ارث").forEach { name ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(17.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, color = Navy, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("به‌زودی", color = Teal, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Text(
                "حقوق این برنامه خصوصی است. محاسبات بر اساس داده شاخص موجود در برنامه انجام می‌شود.",
                color = Color.Gray, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SelectField(
    label: String,
    selected: Int,
    options: List<Pair<Int, String>>,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second ?: "انتخاب"
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Navy)
        Spacer(Modifier.height(5.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
            ) {
                Text(selectedLabel, maxLines = 1)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.second) },
                        onClick = {
                            onSelected(option.first)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DateFields(
    title: String,
    year: Int,
    month: Int,
    years: List<Int>,
    months: List<Int>,
    showMonth: Boolean,
    onYear: (Int) -> Unit,
    onMonth: (Int) -> Unit
) {
    Column {
        Text(title, color = Navy, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SelectField(
                "سال",
                year,
                years.map { it to persianDigits(it.toString()) },
                onYear,
                Modifier.weight(1f)
            )
            if (showMonth) {
                SelectField(
                    "ماه",
                    month,
                    months.map { it to MonthNames[it - 1] },
                    onMonth,
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DelayScreen(
    json: String,
    onBack: () -> Unit,
    onSaveHistory: (HistoryItem) -> Unit,
    onPrint: (Calculation) -> Unit
) {
    val indexes = remember(json) { parseIndexes(json) }
    var amount by remember { mutableStateOf("") }
    var annual by remember { mutableStateOf(false) }
    var startYear by remember { mutableIntStateOf(1404) }
    var startMonth by remember { mutableIntStateOf(1) }
    var endYear by remember { mutableIntStateOf(1405) }
    var endMonth by remember { mutableIntStateOf(8) }
    var calculation by remember { mutableStateOf<Calculation?>(null) }
    var error by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }

    val availableYears = indexes.keys.sorted()
    val years = availableYears.filter { year ->
        if (annual) indexes[year]?.average != null
        else indexes[year]?.months?.any { it != null } == true
    }
    val startMonths = indexes[startYear]?.months?.mapIndexedNotNull { i, value ->
        if (value != null) i + 1 else null
    } ?: emptyList()
    val endMonths = indexes[endYear]?.months?.mapIndexedNotNull { i, value ->
        if (value != null) i + 1 else null
    } ?: emptyList()

    fun clearResult() {
        calculation = null
        error = ""
        saved = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("خسارت تأخیر تأدیه", "محاسبه بر اساس شاخص ماهانه یا متوسط سالانه")
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            TextButton(onClick = onBack) { Text("بازگشت به صفحه اصلی") }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(17.dp)) {
                    Text("مشخصات بدهی", color = Navy,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(15.dp))
                    Text("اصل مبلغ بدهی (تومان)", color = Navy,
                        style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = {
                            amount = formatMoneyInput(it)
                            clearResult()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("مثلاً ۱۰۰٬۰۰۰٬۰۰۰") },
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(Modifier.height(17.dp))
                    Text("روش محاسبه", color = Navy,
                        style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(7.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !annual,
                            onClick = {
                                annual = false
                                val monthlyYears = indexes.keys.filter { y ->
                                    indexes[y]?.months?.any { it != null } == true
                                }.sorted()
                                if (startYear !in monthlyYears) {
                                    startYear = monthlyYears.firstOrNull() ?: 1404
                                }
                                if (endYear !in monthlyYears) {
                                    endYear = monthlyYears.lastOrNull() ?: startYear
                                }
                                val validEndMonths = indexes[endYear]?.months
                                    ?.mapIndexedNotNull { i, v -> if (v != null) i + 1 else null }
                                    ?: emptyList()
                                if (endMonth !in validEndMonths && validEndMonths.isNotEmpty()) {
                                    endMonth = validEndMonths.last()
                                }
                                clearResult()
                            },
                            label = { Text("شاخص ماهانه") }
                        )
                        FilterChip(
                            selected = annual,
                            onClick = {
                                annual = true
                                val annualYears = indexes.keys.filter {
                                    indexes[it]?.average != null
                                }.sorted()
                                if (startYear !in annualYears) {
                                    startYear = annualYears.firstOrNull() ?: 1404
                                }
                                if (endYear !in annualYears) {
                                    endYear = annualYears.lastOrNull() ?: startYear
                                }
                                clearResult()
                            },
                            label = { Text("متوسط سالانه") }
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    DateFields(
                        title = "تاریخ سررسید",
                        year = startYear,
                        month = startMonth,
                        years = years,
                        months = startMonths,
                        showMonth = !annual,
                        onYear = { selected ->
                            startYear = selected
                            val valid = indexes[selected]?.months?.mapIndexedNotNull { i, v ->
                                if (v != null) i + 1 else null
                            } ?: emptyList()
                            if (startMonth !in valid && valid.isNotEmpty()) startMonth = valid.first()
                            clearResult()
                        },
                        onMonth = { startMonth = it; clearResult() }
                    )
                    Spacer(Modifier.height(16.dp))
                    DateFields(
                        title = "تاریخ پرداخت",
                        year = endYear,
                        month = endMonth,
                        years = years,
                        months = endMonths,
                        showMonth = !annual,
                        onYear = { selected ->
                            endYear = selected
                            val valid = indexes[selected]?.months?.mapIndexedNotNull { i, v ->
                                if (v != null) i + 1 else null
                            } ?: emptyList()
                            if (endMonth !in valid && valid.isNotEmpty()) endMonth = valid.last()
                            clearResult()
                        },
                        onMonth = { endMonth = it; clearResult() }
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            try {
                                error = ""
                                calculation = null
                                saved = false
                                val digits = digitsOnly(amount)
                                require(digits.isNotEmpty()) { "لطفاً مبلغ بدهی را وارد کنید." }
                                val money = BigDecimal(digits)
                                require(money > BigDecimal.ZERO) { "مبلغ باید بیشتر از صفر باشد." }
                                val dateOrderValid = if (annual) endYear >= startYear
                                else endYear * 12 + endMonth >= startYear * 12 + startMonth
                                require(dateOrderValid) { "تاریخ پرداخت نمی‌تواند قبل از سررسید باشد." }

                                fun getIndex(year: Int, month: Int): BigDecimal {
                                    val row = indexes[year]
                                        ?: throw IllegalArgumentException("شاخص این سال موجود نیست.")
                                    return if (annual) {
                                        row.average ?: throw IllegalArgumentException(
                                            "متوسط سالانه این سال هنوز منتشر نشده است."
                                        )
                                    } else {
                                        row.months.getOrNull(month - 1)
                                            ?: throw IllegalArgumentException(
                                                "شاخص ${MonthNames[month - 1]} $year موجود نیست."
                                            )
                                    }
                                }

                                val base = getIndex(startYear, startMonth)
                                val current = getIndex(endYear, endMonth)
                                require(base > BigDecimal.ZERO) { "شاخص سررسید معتبر نیست." }
                                val total = money.multiply(current)
                                    .divide(base, 0, RoundingMode.HALF_UP)
                                val damage = total.subtract(money)
                                val startText = if (annual) persianDigits(startYear.toString())
                                    else "${MonthNames[startMonth - 1]} ${persianDigits(startYear.toString())}"
                                val endText = if (annual) persianDigits(endYear.toString())
                                    else "${MonthNames[endMonth - 1]} ${persianDigits(endYear.toString())}"
                                calculation = Calculation(
                                    amount = money,
                                    damage = damage,
                                    total = total,
                                    startText = startText,
                                    endText = endText,
                                    methodText = if (annual) "متوسط سالانه" else "شاخص ماهانه"
                                )
                            } catch (e: Exception) {
                                error = e.message ?: "اطلاعات واردشده معتبر نیست."
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(11.dp)
                    ) {
                        Text("محاسبه خسارت")
                    }
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            calculation?.let { result ->
                Spacer(Modifier.height(15.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(17.dp)) {
                        Text("نتیجه محاسبه", color = Navy,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("${result.startText} تا ${result.endText} · ${result.methodText}",
                            color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(14.dp))
                        ResultLine("اصل بدهی", result.amount)
                        ResultLine("خسارت تأخیر تأدیه", result.damage, highlight = true)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        ResultLine("مبلغ نهایی", result.total, bold = true)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val item = HistoryItem(
                                    amount = result.amount.toPlainString(),
                                    damage = result.damage.toPlainString(),
                                    total = result.total.toPlainString(),
                                    start = result.startText,
                                    end = result.endText,
                                    method = result.methodText
                                )
                                onSaveHistory(item)
                                saved = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !saved,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (saved) "در سوابق ذخیره شد" else "ذخیره در سوابق")
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onPrint(result) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("چاپ / ذخیره گزارش PDF")
                        }
                        TextButton(
                            onClick = {
                                amount = ""
                                clearResult()
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("محاسبه جدید")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ResultLine(
    label: String,
    value: BigDecimal,
    highlight: Boolean = false,
    bold: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = if (highlight) Teal else Navy,
            fontWeight = if (bold || highlight) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${moneyText(value)} تومان",
            color = if (highlight) Teal else Navy,
            fontWeight = if (bold || highlight) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun HistoryScreen(
    items: List<HistoryItem>,
    onBack: () -> Unit,
    onDelete: (Int) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Header("سوابق محاسبات", "محاسبات ذخیره‌شده روی همین دستگاه")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            TextButton(onClick = onBack) { Text("بازگشت به صفحه اصلی") }
            if (items.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Text("هنوز محاسبه‌ای ذخیره نشده است.", Modifier.padding(20.dp),
                        color = Color.Gray)
                }
            } else {
                items.forEachIndexed { index, item ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(15.dp)) {
                            Text("${item.start} تا ${item.end}", color = Navy,
                                fontWeight = FontWeight.Bold)
                            Text(item.method, color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Text("اصل بدهی: ${moneyText(BigDecimal(item.amount))} تومان")
                            Text("خسارت: ${moneyText(BigDecimal(item.damage))} تومان",
                                color = Teal, fontWeight = FontWeight.SemiBold)
                            Text("مبلغ نهایی: ${moneyText(BigDecimal(item.total))} تومان",
                                fontWeight = FontWeight.Bold)
                            TextButton(
                                onClick = { onDelete(index) },
                                modifier = Modifier.align(Alignment.End)
                            ) { Text("حذف سابقه", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
}

private fun printCalculation(context: Context, calculation: Calculation) {
    val html = """
        <!doctype html>
        <html lang="fa" dir="rtl">
        <head>
        <meta charset="utf-8">
        <style>
          body{font-family:Tahoma,Arial,sans-serif;direction:rtl;padding:28px;color:#142b49}
          h1{background:#142b49;color:white;padding:18px;border-radius:10px;font-size:22px}
          .sub{color:#555;margin:18px 0}
          table{width:100%;border-collapse:collapse;margin-top:22px}
          td{border:1px solid #d9e0e8;padding:14px;font-size:15px}
          td:first-child{font-weight:bold;background:#f3f6fa;width:42%}
          .total{color:#078b8c;font-weight:bold;font-size:18px}
          footer{margin-top:40px;color:#777;font-size:11px}
        </style>
        </head>
        <body>
          <h1>عدل‌یار ایران | گزارش خسارت تأخیر تأدیه</h1>
          <div class="sub">روش محاسبه: ${calculation.methodText}<br>
          تاریخ سررسید: ${calculation.startText}<br>
          تاریخ پرداخت: ${calculation.endText}</div>
          <table>
            <tr><td>اصل بدهی</td><td>${moneyText(calculation.amount)} تومان</td></tr>
            <tr><td>خسارت تأخیر تأدیه</td><td>${moneyText(calculation.damage)} تومان</td></tr>
            <tr><td>مبلغ نهایی</td><td class="total">${moneyText(calculation.total)} تومان</td></tr>
          </table>
          <footer>این گزارش توسط برنامه عدل‌یار ایران تهیه شده است.</footer>
        </body></html>
    """.trimIndent()

    val webView = WebView(context)
    webView.settings.defaultTextEncodingName = "UTF-8"
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val adapter = view.createPrintDocumentAdapter("Adlyar-Delay-Report")
            printManager.print(
                "گزارش خسارت تأخیر تأدیه",
                adapter,
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
}

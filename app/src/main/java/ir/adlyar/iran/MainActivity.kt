
package ir.adlyar.iran

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = assets.open("delay.json").bufferedReader().use { it.readText() }
        setContent { MaterialTheme { AdlyarApp(data) } }
    }
}

@Composable
fun AdlyarApp(json: String) {
    var page by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        if (page) {
            DelayScreen(json) { page = false }
        } else {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("عدل‌یار ایران", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(12.dp))
                Text("ابزارهای محاسبات حقوقی")
                Spacer(Modifier.height(24.dp))
                Button(onClick = { page = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("خسارت تأخیر تأدیه")
                }
                Spacer(Modifier.height(10.dp))
                listOf("مهریه", "دیه", "ارث").forEach {
                    OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                        Text(it)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun latinDigits(value: String): String = value.map {
    when (it) {
        in '۰'..'۹' -> '0' + (it - '۰')
        in '٠'..'٩' -> '0' + (it - '٠')
        else -> it
    }
}.joinToString("")

private fun digitsOnly(value: String): String =
    latinDigits(value).filter { it.isDigit() }

private fun formatMoneyInput(value: String): String {
    val digits = digitsOnly(value).trimStart('0')
    if (digits.isEmpty()) return ""
    return DecimalFormat("#,##0").format(digits.toLongOrNull() ?: return "")
}

@Composable
private fun NumberPicker(
    label: String,
    selected: Int,
    values: IntRange,
    onSelected: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(min = 112.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selected.toString())
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                values.forEach { value ->
                    DropdownMenuItem(
                        text = { Text(value.toString()) },
                        onClick = {
                            onSelected(value)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DelayScreen(json: String, onBack: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var startYear by remember { mutableIntStateOf(1404) }
    var startMonth by remember { mutableIntStateOf(1) }
    var endYear by remember { mutableIntStateOf(1405) }
    var endMonth by remember { mutableIntStateOf(8) }
    var annual by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val data = remember(json) {
        JSONObject(json).getJSONObject("years")
    }
    val years = 1375..1405

    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("بازگشت به صفحه اصلی")
        }

        Text(
            "محاسبه خسارت تأخیر تأدیه",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.height(18.dp))
        Text("مبلغ اصل بدهی (تومان)")

        OutlinedTextField(
            value = amount,
            onValueChange = {
                amount = formatMoneyInput(it)
                result = ""
                error = ""
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number
            ),
            placeholder = { Text("مثلاً 100,000,000") }
        )

        Spacer(Modifier.height(18.dp))
        Text("روش محاسبه")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !annual,
                onClick = {
                    annual = false
                    result = ""
                    error = ""
                },
                label = { Text("شاخص ماهانه") }
            )
            FilterChip(
                selected = annual,
                onClick = {
                    annual = true
                    result = ""
                    error = ""
                },
                label = { Text("متوسط سالانه") }
            )
        }

        Spacer(Modifier.height(18.dp))
        Text("تاریخ سررسید")

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberPicker("سال", startYear, years) {
                startYear = it
                result = ""
                error = ""
            }
            if (!annual) {
                NumberPicker("ماه", startMonth, 1..12) {
                    startMonth = it
                    result = ""
                    error = ""
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("تاریخ پرداخت")

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberPicker("سال", endYear, years) {
                endYear = it
                result = ""
                error = ""
            }
            if (!annual) {
                NumberPicker("ماه", endMonth, 1..12) {
                    endMonth = it
                    result = ""
                    error = ""
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = {
                try {
                    error = ""
                    result = ""

                    val moneyText = digitsOnly(amount)
                    require(moneyText.isNotEmpty()) {
                        "لطفاً مبلغ بدهی را وارد کنید."
                    }

                    val money = BigDecimal(moneyText)
                    require(money > BigDecimal.ZERO) {
                        "مبلغ باید بیشتر از صفر باشد."
                    }

                    require(
                        if (annual) endYear >= startYear
                        else endYear * 12 + endMonth >=
                            startYear * 12 + startMonth
                    ) {
                        "تاریخ پرداخت نمی‌تواند قبل از سررسید باشد."
                    }

                    fun index(year: Int, month: Int): BigDecimal {
                        val row = data.optJSONObject(year.toString())
                            ?: throw IllegalArgumentException(
                                "شاخص این سال موجود نیست."
                            )

                        if (annual) {
                            if (row.isNull("average")) {
                                throw IllegalArgumentException(
                                    "متوسط سالانه این سال هنوز منتشر نشده است."
                                )
                            }
                            return BigDecimal(
                                row.getDouble("average").toString()
                            )
                        }

                        val months = row.getJSONArray("months")
                        if (months.isNull(month - 1)) {
                            throw IllegalArgumentException(
                                "شاخص این ماه هنوز منتشر نشده است."
                            )
                        }

                        return BigDecimal(
                            months.getDouble(month - 1).toString()
                        )
                    }

                    val base = index(startYear, startMonth)
                    val current = index(endYear, endMonth)

                    require(base > BigDecimal.ZERO) {
                        "شاخص سررسید معتبر نیست."
                    }

                    val finalAmount = money.multiply(current)
                        .divide(base, 0, RoundingMode.HALF_UP)

                    val damage = finalAmount.subtract(money)
                    val formatter = DecimalFormat("#,##0")

                    result =
                        "اصل بدهی: ${formatter.format(money)} تومان\n" +
                        "خسارت تأخیر: ${formatter.format(damage)} تومان\n" +
                        "مبلغ نهایی: ${formatter.format(finalAmount)} تومان"

                } catch (e: Exception) {
                    error = e.message ?: "اطلاعات واردشده معتبر نیست."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("محاسبه")
        }

        Spacer(Modifier.height(16.dp))

        if (error.isNotEmpty()) {
            Text(error, color = MaterialTheme.colorScheme.error)
        }

        if (result.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "نتیجه محاسبه",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(12.dp))
                    result.lines().forEach {
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

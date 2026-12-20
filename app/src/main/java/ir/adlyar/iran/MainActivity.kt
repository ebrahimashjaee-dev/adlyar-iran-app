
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

        val data = assets.open("delay.json")
            .bufferedReader().use { it.readText() }

        setContent {
            MaterialTheme {
                AdlyarApp(data)
            }
        }
    }
}

@Composable
fun AdlyarApp(json: String) {
    var page by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize()) {
        if (page) {
            DelayScreen(json) { page = false }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("عدل‌یار ایران", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(20.dp))
                Text("ابزارهای محاسبات حقوقی")
                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = { page = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("خسارت تأخیر تأدیه")
                }

                Spacer(Modifier.height(12.dp))
                listOf("مهریه", "دیه", "ارث").forEach {
                    OutlinedButton(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(it)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun DelayScreen(json: String, onBack: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var startYear by remember { mutableStateOf("1404") }
    var startMonth by remember { mutableStateOf("1") }
    var endYear by remember { mutableStateOf("1405") }
    var endMonth by remember { mutableStateOf("8") }
    var annual by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val data = remember(json) { JSONObject(json).getJSONObject("years") }

    Column(
        modifier = Modifier
            .fillMaxSize()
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

        Spacer(Modifier.height(16.dp))

        Text("مبلغ اصل بدهی (تومان)")
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            placeholder = { Text("مثلاً 100000000") }
        )

        Spacer(Modifier.height(12.dp))
        Text("روش محاسبه")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !annual,
                onClick = { annual = false; result = ""; error = "" },
                label = { Text("شاخص ماهانه") }
            )
            FilterChip(
                selected = annual,
                onClick = { annual = true; result = ""; error = "" },
                label = { Text("متوسط سالانه") }
            )
        }

        Spacer(Modifier.height(12.dp))
        Text("تاریخ سررسید")

        OutlinedTextField(
            value = startYear,
            onValueChange = { startYear = it },
            label = { Text("سال") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        if (!annual) {
            OutlinedTextField(
                value = startMonth,
                onValueChange = { startMonth = it },
                label = { Text("ماه (۱ تا ۱۲)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Spacer(Modifier.height(12.dp))
        Text("تاریخ پرداخت")

        OutlinedTextField(
            value = endYear,
            onValueChange = { endYear = it },
            label = { Text("سال") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        if (!annual) {
            OutlinedTextField(
                value = endMonth,
                onValueChange = { endMonth = it },
                label = { Text("ماه (۱ تا ۱۲)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                try {
                    error = ""
                    result = ""

                    fun number(s: String): Int =
                        s.map {
                            when (it) {
                                in '۰'..'۹' -> '0' + (it - '۰')
                                in '٠'..'٩' -> '0' + (it - '٠')
                                else -> it
                            }
                        }.joinToString("").toInt()

                    val moneyText = amount
                        .replace(",", "")
                        .replace("٬", "")
                        .map {
                            when (it) {
                                in '۰'..'۹' -> '0' + (it - '۰')
                                in '٠'..'٩' -> '0' + (it - '٠')
                                else -> it
                            }
                        }.joinToString("")

                    val money = BigDecimal(moneyText)
                    require(money > BigDecimal.ZERO) { "مبلغ باید بیشتر از صفر باشد." }

                    val sy = number(startYear)
                    val ey = number(endYear)

                    val sm = if (annual) 1 else number(startMonth)
                    val em = if (annual) 1 else number(endMonth)

                    require(sy in 1375..1405 && ey in 1375..1405) {
                        "سال باید بین ۱۳۷۵ تا ۱۴۰۵ باشد."
                    }
                    require(sm in 1..12 && em in 1..12) {
                        "ماه باید بین ۱ تا ۱۲ باشد."
                    }
                    require(
                        if (annual) ey >= sy
                        else ey * 12 + em >= sy * 12 + sm
                    ) { "تاریخ پرداخت نمی‌تواند قبل از سررسید باشد." }

                    fun index(year: Int, month: Int): BigDecimal {
                        val row = data.optJSONObject(year.toString())
                            ?: throw Exception("شاخص این سال موجود نیست.")

                        if (annual) {
                            if (row.isNull("average"))
                                throw Exception("متوسط سالانه این سال هنوز منتشر نشده است.")
                            return BigDecimal(row.getDouble("average").toString())
                        }

                        val months = row.getJSONArray("months")
                        if (months.isNull(month - 1))
                            throw Exception("شاخص این ماه هنوز منتشر نشده است.")

                        return BigDecimal(months.getDouble(month - 1).toString())
                    }

                    val base = index(sy, sm)
                    val current = index(ey, em)

                    val updated = money.multiply(current)
                        .divide(base, 0, RoundingMode.HALF_UP)

                    val damage = updated.subtract(money)
                    val formatter = DecimalFormat("#,##0")

                    result = """
                        اصل بدهی: ${formatter.format(money)}
                        خسارت خالص: ${formatter.format(damage)}
                        مجموع اصل و خسارت: ${formatter.format(updated)}
                    """.trimIndent()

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
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("نتیجه محاسبه", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    result.lines().forEach {
                        Text(it, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(30.dp))
    }
}

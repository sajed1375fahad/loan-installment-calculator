package ir.loaninstallment.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFFF1F5F9)
private val Brand = Color(0xFF0F766E)
private val Brand2 = Color(0xFF0D9488)
private val Ink = Color(0xFF0F172A)
private val Muted = Color(0xFF64748B)
private val fa = Locale("fa", "IR")
private val gson = Gson()

data class LoanInput(val amount: Double, val rate: Double, val duration: Int, val unit: String, val months: Int)
data class LoanResult(val payment: Double, val total: Double, val interest: Double, val monthlyRate: Double, val months: Int)
data class SavedLoan(val id: Long, val title: String, val input: LoanInput, val result: LoanResult, val savedAt: Long)

private fun latinDigits(value: String): String = value
    .replace(Regex("[۰-۹]")) { (it.value[0] - '۰').toString() }
    .replace(Regex("[٠-٩]")) { (it.value[0] - '٠').toString() }
    .replace('٫', '.')
    .replace(",", "")
    .replace("٬", "")

private fun number(value: Double): String = NumberFormat.getNumberInstance(fa).format(value.toLong())
private fun decimal(value: Double): String = NumberFormat.getNumberInstance(fa).apply { maximumFractionDigits = 2 }.format(value)

private fun compute(amount: Double, rate: Double, duration: Int, unit: String): Pair<LoanInput, LoanResult> {
    val months = if (unit == "year") duration * 12 else duration
    val monthly = (rate / 100.0) / 12.0
    val payment = if (monthly == 0.0) amount / months else {
        val power = Math.pow(1.0 + monthly, months.toDouble())
        amount * monthly * power / (power - 1.0)
    }
    val total = payment * months
    return LoanInput(amount, rate, duration, unit, months) to LoanResult(payment, total, total - amount, monthly, months)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LoanCalculatorApp() }
    }
}

@Composable
fun LoanCalculatorApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("loan_saved_v1", 0) }
    var page by remember { mutableStateOf("calc") }
    var amount by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("month") }
    var error by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Pair<LoanInput, LoanResult>?>(null) }
    var toast by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var showSave by remember { mutableStateOf(false) }
    var deleteItem by remember { mutableStateOf<SavedLoan?>(null) }
    var saved by remember {
        mutableStateOf<MutableList<SavedLoan>>(
            runCatching {
                val type = object : TypeToken<MutableList<SavedLoan>>() {}.type
                gson.fromJson<MutableList<SavedLoan>>(prefs.getString("items", "[]"), type) ?: mutableListOf()
            }.getOrDefault(mutableListOf())
        )
    }

    fun persist() { prefs.edit().putString("items", gson.toJson(saved)).apply() }
    fun calculate(): Boolean {
        val a = latinDigits(amount).toDoubleOrNull()
        val r = latinDigits(rate).toDoubleOrNull()
        val d = latinDigits(duration).toIntOrNull()
        error = when {
            a == null || !a.isFinite() || a <= 0 -> "مبلغ وام باید بیشتر از صفر باشد."
            r == null || !r.isFinite() || r !in 0.0..100.0 -> "نرخ سود باید بین صفر تا ۱۰۰ باشد."
            d == null || d <= 0 -> "مدت باید عدد صحیح مثبت باشد."
            (if (unit == "year") d.toLong() * 12 else d.toLong()) > 600 -> "حداکثر تعداد اقساط ۶۰۰ ماه است."
            else -> ""
        }
        if (error.isNotEmpty()) return false
        result = compute(a!!, r!!, d!!, unit)
        return true
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Brand, secondary = Brand2, background = Bg, surface = Color.White)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Scaffold(
                containerColor = Bg,
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(page == "calc", { page = "calc" }, icon = { Icon(Icons.Default.Calculate, null) }, label = { Text("محاسبه") })
                        NavigationBarItem(page == "result", { page = "result" }, icon = { Icon(Icons.Default.BarChart, null) }, label = { Text("نتیجه") })
                        NavigationBarItem(page == "saved", { page = "saved" }, icon = { Icon(Icons.Default.Bookmark, null) }, label = { Text("ذخیره‌شده‌ها") })
                    }
                }
            ) { inset ->
                LazyColumn(
                    Modifier.fillMaxSize().padding(inset),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column {
                            Text("ماشین حساب اقساط", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
                        }
                    }
                    when (page) {
                        "calc" -> {
                            item {
                                Surface(color = Color.White, shape = RoundedCornerShape(22.dp), shadowElevation = 3.dp) {
                                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text("اطلاعات وام", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                        LoanInputField("مبلغ وام", amount, { amount = it.filter(Char::isDigit); error = "" }, "تومان", KeyboardType.Number, "مثلاً ۱۰۰۰۰۰۰۰۰")
                                        LoanInputField("نرخ سود سالانه", rate, { rate = it.filter { c -> c.isDigit() || c == '.' || c == '٫' }; error = "" }, "درصد", KeyboardType.Decimal, "مثلاً ۱۸")
                                        LoanInputField("مدت بازپرداخت", duration, { duration = it.filter(Char::isDigit); error = "" }, "", KeyboardType.Number, "مثلاً ۲۴")
                                        Text("واحد مدت", fontWeight = FontWeight.SemiBold)
                                        Row(Modifier.fillMaxWidth().background(Bg, RoundedCornerShape(13.dp)).padding(4.dp)) {
                                            UnitChoice("ماه", unit == "month", Modifier.weight(1f)) { unit = "month"; error = ""; if (result != null && calculate()) page = "result" }
                                            UnitChoice("سال", unit == "year", Modifier.weight(1f)) { unit = "year"; error = ""; if (result != null && calculate()) page = "result" }
                                        }
                                        if (error.isNotEmpty()) Text(error, color = Color(0xFFDC2626), fontSize = 12.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(onClick = { if (calculate()) { page = "result"; toast = "محاسبه انجام شد" } }, modifier = Modifier.weight(1f).height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Brand)) { Text("محاسبه", fontWeight = FontWeight.Bold) }
                                            OutlinedButton(onClick = { amount = ""; rate = ""; duration = ""; error = ""; result = null }, modifier = Modifier.height(54.dp)) { Text("پاک کردن") }
                                        }
                                    }
                                }
                            }
                            item {
                                Surface(color = Color.White, shape = RoundedCornerShape(18.dp), shadowElevation = 2.dp) {
                                    Column(Modifier.padding(18.dp)) {
                                        Text("راهنمای سریع", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                        Spacer(Modifier.height(8.dp))
                                        Text("قسط = P × i × (1+i)ⁿ ÷ ((1+i)ⁿ − 1)", color = Brand, fontWeight = FontWeight.SemiBold)
                                        Text("P مبلغ وام، i نرخ سود ماهانه و n تعداد اقساط است. در سود صفر، مبلغ وام بر تعداد ماه‌ها تقسیم می‌شود.", color = Muted, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                        "result" -> {
                            val current = result
                            if (current == null) {
                                item { EmptyPanel("هنوز محاسبه‌ای انجام نشده", "ابتدا اطلاعات وام را وارد کنید.") { page = "calc" } }
                            } else {
                                val (input, res) = current
                                item {
                                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Brand, Brand2)), RoundedCornerShape(22.dp)).padding(22.dp)) {
                                        Text("قسط ماهانه", color = Color.White.copy(alpha = .85f))
                                        Text(number(res.payment), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                                        Text("تومان", color = Color.White.copy(alpha = .8f))
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Metric("کل مبلغ پرداختی", number(res.total), Modifier.weight(1f))
                                        Metric("مجموع سود", number(res.interest), Modifier.weight(1f))
                                    }
                                }
                                item {
                                    Surface(color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 2.dp) {
                                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                            Text("جزئیات محاسبه", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                            Detail("اصل وام", "${number(input.amount)} تومان")
                                            Detail("نرخ سالانه", "${decimal(input.rate)}٪")
                                            Detail("نرخ ماهانه", "${decimal(res.monthlyRate * 100)}٪")
                                            Detail("تعداد اقساط", "${number(res.months.toDouble())} ماه")
                                            Detail("مدت", "${input.duration} ${if (input.unit == "year") "سال" else "ماه"}")
                                            Detail("نسبت سود به اصل", "${decimal(res.interest / input.amount * 100)}٪")
                                        }
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(onClick = { showSave = true; title = "" }, modifier = Modifier.weight(1f).height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Brand)) { Text("ذخیره محاسبه") }
                                        OutlinedButton(onClick = { page = "calc" }, modifier = Modifier.weight(1f).height(52.dp)) { Text("ویرایش ورودی‌ها") }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (saved.isEmpty()) item { EmptyPanel("هنوز محاسبه‌ای ذخیره نشده", "بعد از محاسبه، آن را ذخیره کنید.") { page = "calc" } }
                            else items(saved, key = { it.id }) { item ->
                                SavedLoanCard(item,
                                    onOpen = {
                                        amount = item.input.amount.toLong().toString()
                                        rate = item.input.rate.toString()
                                        duration = item.input.duration.toString()
                                        unit = item.input.unit
                                        result = item.input to item.result
                                        page = "result"
                                    },
                                    onDelete = { deleteItem = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSave) AlertDialog(
        onDismissRequest = { showSave = false },
        title = { Text("ذخیره محاسبه") },
        text = { OutlinedTextField(title, { title = it }, label = { Text("عنوان محاسبه") }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = {
                result?.let { current ->
                    saved = (listOf(SavedLoan(System.currentTimeMillis(), title.trim().ifEmpty { "بدون عنوان" }, current.first, current.second, System.currentTimeMillis())) + saved).toMutableList()
                    persist()
                    toast = "محاسبه ذخیره شد"
                }
                showSave = false
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = { showSave = false }) { Text("انصراف") } }
    )

    deleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteItem = null },
            title = { Text("حذف محاسبه") },
            text = { Text("آیا از حذف «${target.title}» مطمئن هستید؟") },
            confirmButton = {
                TextButton(onClick = {
                    saved = saved.filterNot { it.id == target.id }.toMutableList()
                    persist()
                    deleteItem = null
                    toast = "محاسبه حذف شد"
                }) { Text("حذف", color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { deleteItem = null }) { Text("انصراف") } }
        )
    }

    LaunchedEffect(toast) {
        if (toast.isNotEmpty()) {
            kotlinx.coroutines.delay(2200)
            toast = ""
        }
    }
    if (toast.isNotEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(color = Ink, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(bottom = 82.dp)) {
            Text(toast, color = Color.White, modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp))
        }
    }
}

@Composable
private fun LoanInputField(label: String, value: String, onValue: (String) -> Unit, suffix: String, keyboard: KeyboardType, hint: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        OutlinedTextField(
            value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            placeholder = { Text(hint, color = Muted.copy(alpha = 0.65f)) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            trailingIcon = { if (suffix.isNotEmpty()) Text(suffix, color = Muted, modifier = Modifier.padding(end = 8.dp)) },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Color(0xFFE2E8F0))
        )
    }
}

@Composable
private fun UnitChoice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier.height(48.dp).clickable(onClick = onClick), color = if (selected) Color.White else Color.Transparent,
        shape = RoundedCornerShape(11.dp), shadowElevation = if (selected) 2.dp else 0.dp) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) Brand else Muted, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Metric(title: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = Color.White, shape = RoundedCornerShape(17.dp), shadowElevation = 2.dp) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(7.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("تومان", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Muted, fontSize = 13.sp)
            Text(value, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.End)
        }
        HorizontalDivider(color = Bg)
    }
}

@Composable
private fun EmptyPanel(title: String, description: String, onAction: () -> Unit) {
    Surface(color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📊", fontSize = 38.sp)
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(description, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(15.dp))
            Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = Brand)) { Text("شروع محاسبه") }
        }
    }
}

@Composable
private fun SavedLoanCard(item: SavedLoan, onOpen: () -> Unit, onDelete: () -> Unit) {
    Surface(color = Color.White, shape = RoundedCornerShape(19.dp), shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(item.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(SimpleDateFormat("yyyy/MM/dd - HH:mm", fa).format(Date(item.savedAt)), color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Detail("قسط ماهانه", number(item.result.payment))
            Detail("کل پرداختی", number(item.result.total))
            Detail("مجموع سود", number(item.result.interest))
            Detail("مبلغ وام", number(item.input.amount))
            Detail("نرخ سالانه", "${decimal(item.input.rate)}٪")
            Detail("مدت", "${item.input.duration} ${if (item.input.unit == "year") "سال" else "ماه"}")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpen, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Brand)) { Text("باز کردن") }
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("حذف", color = Color(0xFFDC2626)) }
            }
        }
    }
}

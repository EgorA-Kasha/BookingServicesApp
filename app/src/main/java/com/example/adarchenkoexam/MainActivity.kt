package com.example.adarchenkoexam

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private var year = 0
    private var month = 0
    private var day = 0

    private var hour = 10
    private var minute = 0

    private var dateSelected = false
    private var timeSelected = false

    data class Booking(val time: Long, val master: String)

    private val bookings = mutableListOf<Booking>() // список записей

    private lateinit var spinnerMaster: Spinner
    private lateinit var btnDate: Button
    private lateinit var btnTime: Button
    private lateinit var btnBook: Button
    private lateinit var btnClear: Button
    private lateinit var tvResult: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        spinnerMaster = findViewById(R.id.spinnerMaster)
        btnDate = findViewById(R.id.btnDate)
        btnTime = findViewById(R.id.btnTime)
        btnBook = findViewById(R.id.btnBook)
        btnClear = findViewById(R.id.btnClear)
        tvResult = findViewById(R.id.tvResult)

        loadBookings() // загрузка сохранённых записей из памяти

        val masters = listOf("Выберите категорию", "Терапевт", "Стоматолог", "Парикмахер", "Мастер маникюра")
        spinnerMaster.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, masters)

        val now = Calendar.getInstance()
        year = now.get(Calendar.YEAR)
        month = now.get(Calendar.MONTH)
        day = now.get(Calendar.DAY_OF_MONTH)

        // запрос на разрешение показа уведомлений
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }

        btnDate.setOnClickListener {
            val dialog = DatePickerDialog(this, { _, y, m, d ->
                year = y
                month = m
                day = d
                dateSelected = true
                btnDate.text = "Дата: %02d.%02d.%d".format(day, month + 1, year)
            }, year, month, day)
            dialog.datePicker.minDate = System.currentTimeMillis() - 1000
            dialog.show()
        }

        btnTime.setOnClickListener {
            TimePickerDialog(this, { _, h, min ->
                hour = h
                minute = min
                timeSelected = true
                btnTime.text = "Время: %02d:%02d".format(hour, minute)
            }, hour, minute, true).show()
        }

        // Создание записи
        btnBook.setOnClickListener {
            if (spinnerMaster.selectedItemPosition == 0) {
                Toast.makeText(this, "Выберите категорию", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // проверка ан выбор даты и времени
            if (!dateSelected || !timeSelected) {
                Toast.makeText(this, "Выберите дату и время", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedCal = Calendar.getInstance().apply {
                set(year, month, day, hour, minute, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // запрет записи на прошедшее время
            if (selectedCal.timeInMillis <= System.currentTimeMillis()) {
                Toast.makeText(this, "Нельзя записаться на прошедшее время", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // проверка, что до любой другой записи минимум 15 минут
            for (b in bookings) {
                if (abs(selectedCal.timeInMillis - b.time) < 15 * 60 * 1000L) {
                    Toast.makeText(this, "Минимальная разница между записями — 15 минут", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
            }

            // получение выбранного мастера и вывод окна подтверждения
            val master = spinnerMaster.selectedItem.toString()
            AlertDialog.Builder(this)
                .setTitle("Подтверждение записи")
                .setMessage("Записаться к $master на %02d.%02d.%d в %02d:%02d?".format(day, month + 1, year, hour, minute))
                .setPositiveButton("Подтвердить") { _, _ ->
                    bookings.add(Booking(selectedCal.timeInMillis, master)) // сохранение записи в список и в память
                    saveBookings()

                    confirmBooking(master, selectedCal.timeInMillis)

                    spinnerMaster.setSelection(0)
                    dateSelected = false
                    timeSelected = false
                    btnDate.text = "Выбрать дату"
                    btnTime.text = "Выбрать время"
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        // очистка записей
        btnClear.setOnClickListener {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            for (i in bookings.indices) {
                val pendingIntent = PendingIntent.getBroadcast(
                    this,
                    i,
                    Intent(this, ReminderReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.cancel(pendingIntent)
            }
            bookings.clear()
            saveBookings()
            tvResult.text = ""
            Toast.makeText(this, "Все записи удалены", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveBookings() {
        val data = bookings.joinToString(";") { "${it.time}|${it.master}" }
        getSharedPreferences("booking_prefs", MODE_PRIVATE)
            .edit()
            .putString("bookings", data)
            .apply()
    }

    // загрузка записей из SharedPreferences при запуске приложения
    private fun loadBookings() {
        val data = getSharedPreferences("booking_prefs", MODE_PRIVATE)
            .getString("bookings", "") ?: ""
        bookings.clear()
        if (data.isNotEmpty()) {
            data.split(";").forEach {
                val parts = it.split("|")
                if (parts.size == 2) {
                    bookings.add(Booking(parts[0].toLong(), parts[1]))
                }
            }
        }
        showBookings()
    }

    private fun showBookings() {
        tvResult.text = bookings.joinToString("\n") { b ->
            val c = Calendar.getInstance().apply { timeInMillis = b.time }
            "%s — %02d.%02d.%d %02d:%02d".format(
                b.master,
                c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.MONTH) + 1,
                c.get(Calendar.YEAR),
                c.get(Calendar.HOUR_OF_DAY),
                c.get(Calendar.MINUTE)
            )
        }
    }

    // подтверждает запись, обновляет экран и ставит будильник для ReminderReceiver
    private fun confirmBooking(master: String, bookingMillis: Long) {
        showBookings()
        Toast.makeText(this, "Запись подтверждена", Toast.LENGTH_SHORT).show()

        // предупреждение, если пользователь запретил уведомления
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Разрешите уведомления в настройках приложения", Toast.LENGTH_LONG).show()
        }

        // время напоминания — за 15 минут до записи
        val reminderTime = Calendar.getInstance().apply {
            timeInMillis = bookingMillis
            add(Calendar.MINUTE, -15)
        }

        // если до записи меньше 15 минут, ставим уведомление через 5 секунд
        if (reminderTime.timeInMillis <= System.currentTimeMillis()) {
            reminderTime.timeInMillis = System.currentTimeMillis() + 5000
        }

        // уведомление
        val intent = Intent(this, ReminderReceiver::class.java).putExtra("master", master)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            bookings.size,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // точный будильник через AlarmManager
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTime.timeInMillis, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTime.timeInMillis, pendingIntent)
        }
    }
}
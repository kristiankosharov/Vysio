package com.vysio.search

import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import java.time.LocalDate

private fun n(id: Long, kind: NoteKind, title: String, text: String, todos: List<String> = emptyList(), date: String? = null, amount: Double? = null) =
    Note(id, kind, title, text, date?.let(LocalDate::parse), amount, todos, photoPath = null)

/** Twelve everyday notes for the tests that run the real model. */
val sampleNotes = listOf(
    n(1, NoteKind.BILL, "Electricity bill", "Power company. Consumption 312 kWh. Amount due 1,240. Pay by 18 December.", listOf("Pay electricity"), "2026-12-18", 1240.0),
    n(2, NoteKind.HANDWRITTEN, "Dentist", "Dr. Mehta, 5 pm Friday. Bring the X-ray from last time.", date = "2026-12-19"),
    n(3, NoteKind.INVITE, "Riya & Arjun's wedding", "Together with their families, Riya and Arjun invite you to celebrate their marriage. Sangeet on Friday, ceremony Saturday 7 pm, Grand Palace Hall.", date = "2026-12-26"),
    n(4, NoteKind.WHITEBOARD, "Sprint planning", "Goals: fix login crash on Android 15, ship dark mode, migrate payments API. Owners: Sam - login, Priya - dark mode.", listOf("Fix login crash", "Ship dark mode")),
    n(5, NoteKind.HANDWRITTEN, "Groceries", "Milk, eggs, bread, tomatoes, rice 5 kg, dal, coffee", listOf("Milk", "Eggs", "Bread")),
    n(6, NoteKind.HANDWRITTEN, "Mummy ki dawai", "Mummy ki BP ki dawai khatam ho gayi hai. Telma 40 aur Ecosprin laani hai, chemist se.", listOf("Buy Telma 40", "Buy Ecosprin")),
    n(7, NoteKind.BILL, "Car service invoice", "Oil change, brake pads replaced, wheel alignment. Next service at 45,000 km.", amount = 6800.0),
    n(8, NoteKind.BILL, "Rent receipt", "Received from Kristian the rent for flat 4B for December. Landlord: S. Kapoor.", amount = 25000.0),
    n(9, NoteKind.OTHER, "Boarding pass", "Flight AI 865 Mumbai to Delhi. Gate 32, boarding 06:15, seat 14C.", date = "2026-12-22"),
    n(10, NoteKind.INVITE, "Parent-teacher meeting", "Class 4B parents are requested to meet the class teacher on Saturday at 10 am to discuss term results."),
    n(11, NoteKind.BILL, "Gym membership", "Annual membership renewed. FitZone, valid till November 2027.", amount = 18000.0),
    n(12, NoteKind.OTHER, "Passport renewal", "Appointment at Passport Seva Kendra. Carry old passport, Aadhaar and address proof. Token 117.", date = "2027-01-08"),
    )

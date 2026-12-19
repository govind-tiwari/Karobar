package com.example.ui

data class AppStrings(
  val navHome: String,
  val navParties: String,
  val navItems: String,
  val navBills: String,
  val navTools: String,
  val createBill: String,
  val toCollect: String,
  val toPay: String,
  val monthSales: String,
  val cashAndBank: String,
  val quickActions: String,
  val reports: String,
  val expenses: String,
  val godowns: String,
  val calculator: String,
  val recycleBin: String,
  val voiceBill: String,
  val scanBill: String,
)

object AppLocalization {
  fun forLang(lang: String): AppStrings =
    when (lang) {
      "hi" ->
        AppStrings(
          navHome = "होम",
          navParties = "पार्टी",
          navItems = "आइटम",
          navBills = "बिल",
          navTools = "टूल्स",
          createBill = "नया बिल",
          toCollect = "लेना है",
          toPay = "देना है",
          monthSales = "मासिक बिक्री",
          cashAndBank = "कैश और बैंक",
          quickActions = "त्वरित कार्य",
          reports = "रिपोर्ट्स",
          expenses = "खर्च",
          godowns = "गोदाम",
          calculator = "कैलकुलेटर",
          recycleBin = "रीसाइकल बिन",
          voiceBill = "वॉइस बिल",
          scanBill = "बिल स्कैन",
        )
      "gu" ->
        AppStrings(
          navHome = "હોમ",
          navParties = "પાર્ટી",
          navItems = "આઇટમ",
          navBills = "બિલ",
          navTools = "ટૂલ્સ",
          createBill = "નવું બિલ",
          toCollect = "લેવાના",
          toPay = "આપવાના",
          monthSales = "માસિક વેચાણ",
          cashAndBank = "કેશ અને બેંક",
          quickActions = "ઝડપી ક્રિયાઓ",
          reports = "રિપોર્ટ્સ",
          expenses = "ખર્ચ",
          godowns = "ગોડાઉન",
          calculator = "કેલ્ક્યુલેટર",
          recycleBin = "રીસાયકલ બિન",
          voiceBill = "વોઈસ બિલ",
          scanBill = "બિલ સ્કેન",
        )
      "hig" ->
        AppStrings(
          navHome = "Home",
          navParties = "Parties",
          navItems = "Items",
          navBills = "Bills",
          navTools = "Tools",
          createBill = "Naya Bill",
          toCollect = "Lena Hai",
          toPay = "Dena Hai",
          monthSales = "Month Sales",
          cashAndBank = "Cash & Bank",
          quickActions = "Quick Actions",
          reports = "Reports",
          expenses = "Kharcha",
          godowns = "Godown",
          calculator = "Calculator",
          recycleBin = "Recycle Bin",
          voiceBill = "Voice Bill",
          scanBill = "Scan Bill",
        )
      else ->
        AppStrings(
          navHome = "Home",
          navParties = "Parties",
          navItems = "Items",
          navBills = "Bills",
          navTools = "Tools",
          createBill = "Create Bill",
          toCollect = "To Collect",
          toPay = "To Pay",
          monthSales = "Month Sales",
          cashAndBank = "Cash & Bank",
          quickActions = "Quick Actions",
          reports = "Reports",
          expenses = "Expenses",
          godowns = "Godowns",
          calculator = "Calculator",
          recycleBin = "Recycle Bin",
          voiceBill = "Voice Bill",
          scanBill = "Scan Bill",
        )
    }

  val languages = listOf(
    "en" to "English",
    "hi" to "हिन्दी (Hindi)",
    "gu" to "ગુજરાતી (Gujarati)",
    "hig" to "Hinglish",
  )
}

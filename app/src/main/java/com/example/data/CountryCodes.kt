package com.example.data

import java.util.Locale

data class CountryCode(
    val iso: String,
    val name: String,
    val dialCode: String,
    val example: String = ""
) {
    /** Regional indicator flag emoji computed from ISO 3166-1 alpha-2 code. */
    val flag: String
        get() {
            if (iso.length != 2) return "🌐"
            val first = Character.codePointAt(iso.uppercase(Locale.US), 0) - 'A'.code + 0x1F1E6
            val second = Character.codePointAt(iso.uppercase(Locale.US), 1) - 'A'.code + 0x1F1E6
            return String(Character.toChars(first)) + String(Character.toChars(second))
        }

    val dialDigits: String
        get() = dialCode.filter { it.isDigit() }
}

/**
 * Comprehensive ITU-T E.164 catalog of world country & territory calling codes.
 */
object CountryCodes {

    val all: List<CountryCode> = listOf(
        CountryCode("AF", "Afghanistan", "+93", "70 123 4567"),
        CountryCode("AX", "Åland Islands", "+358", "41 2345678"),
        CountryCode("AL", "Albania", "+355", "66 123 4567"),
        CountryCode("DZ", "Algeria", "+213", "551 23 45 67"),
        CountryCode("AS", "American Samoa", "+1684", "733 1234"),
        CountryCode("AD", "Andorra", "+376", "312 345"),
        CountryCode("AO", "Angola", "+244", "923 123 456"),
        CountryCode("AI", "Anguilla", "+1264", "235 1234"),
        CountryCode("AG", "Antigua and Barbuda", "+1268", "464 1234"),
        CountryCode("AR", "Argentina", "+54", "9 11 2345 6789"),
        CountryCode("AM", "Armenia", "+374", "77 123456"),
        CountryCode("AW", "Aruba", "+297", "560 1234"),
        CountryCode("AU", "Australia", "+61", "412 345 678"),
        CountryCode("AT", "Austria", "+43", "664 123456"),
        CountryCode("AZ", "Azerbaijan", "+994", "40 123 45 67"),
        CountryCode("BS", "Bahamas", "+1242", "359 1234"),
        CountryCode("BH", "Bahrain", "+973", "3600 1234"),
        CountryCode("BD", "Bangladesh", "+880", "1812 345678"),
        CountryCode("BB", "Barbados", "+1246", "250 1234"),
        CountryCode("BY", "Belarus", "+375", "29 491 1911"),
        CountryCode("BE", "Belgium", "+32", "470 12 34 56"),
        CountryCode("BZ", "Belize", "+501", "622 1234"),
        CountryCode("BJ", "Benin", "+229", "90 01 12 34"),
        CountryCode("BM", "Bermuda", "+1441", "370 1234"),
        CountryCode("BT", "Bhutan", "+975", "17 12 34 56"),
        CountryCode("BO", "Bolivia", "+591", "71234567"),
        CountryCode("BQ", "Bonaire, Sint Eustatius and Saba", "+599", "318 1234"),
        CountryCode("BA", "Bosnia and Herzegovina", "+387", "61 123 456"),
        CountryCode("BW", "Botswana", "+267", "71 123 456"),
        CountryCode("BR", "Brazil", "+55", "11 96123 4567"),
        CountryCode("IO", "British Indian Ocean Territory", "+246", "380 1234"),
        CountryCode("VG", "British Virgin Islands", "+1284", "300 1234"),
        CountryCode("BN", "Brunei", "+673", "712 3456"),
        CountryCode("BG", "Bulgaria", "+359", "88 123 4567"),
        CountryCode("BF", "Burkina Faso", "+226", "70 12 34 56"),
        CountryCode("BI", "Burundi", "+257", "79 56 12 34"),
        CountryCode("KH", "Cambodia", "+855", "91 234 567"),
        CountryCode("CM", "Cameroon", "+237", "6 71 23 45 67"),
        CountryCode("CA", "Canada", "+1", "506 234 5678"),
        CountryCode("CV", "Cape Verde", "+238", "991 12 34"),
        CountryCode("KY", "Cayman Islands", "+1345", "323 1234"),
        CountryCode("CF", "Central African Republic", "+236", "70 01 23 45"),
        CountryCode("TD", "Chad", "+235", "63 01 23 45"),
        CountryCode("CL", "Chile", "+56", "9 6123 4567"),
        CountryCode("CN", "China", "+86", "131 2345 6789"),
        CountryCode("CX", "Christmas Island", "+61", "412 345 678"),
        CountryCode("CC", "Cocos (Keeling) Islands", "+61", "412 345 678"),
        CountryCode("CO", "Colombia", "+57", "321 1234567"),
        CountryCode("KM", "Comoros", "+269", "321 23 45"),
        CountryCode("CG", "Congo (Republic)", "+242", "06 123 4567"),
        CountryCode("CD", "Congo (DRC)", "+243", "991 234 567"),
        CountryCode("CK", "Cook Islands", "+682", "71 234"),
        CountryCode("CR", "Costa Rica", "+506", "8312 3456"),
        CountryCode("CI", "Côte d'Ivoire", "+225", "01 23 45 67 89"),
        CountryCode("HR", "Croatia", "+385", "92 123 4567"),
        CountryCode("CU", "Cuba", "+53", "5 1234567"),
        CountryCode("CW", "Curaçao", "+599", "9 518 1234"),
        CountryCode("CY", "Cyprus", "+357", "96 123456"),
        CountryCode("CZ", "Czechia", "+420", "601 123 456"),
        CountryCode("DK", "Denmark", "+45", "32 12 34 56"),
        CountryCode("DJ", "Djibouti", "+253", "77 83 10 01"),
        CountryCode("DM", "Dominica", "+1767", "225 1234"),
        CountryCode("DO", "Dominican Republic", "+1809", "234 5678"),
        CountryCode("EC", "Ecuador", "+593", "99 123 4567"),
        CountryCode("EG", "Egypt", "+20", "10 0123 4567"),
        CountryCode("SV", "El Salvador", "+503", "7012 3456"),
        CountryCode("GQ", "Equatorial Guinea", "+240", "222 123 456"),
        CountryCode("ER", "Eritrea", "+291", "7 123 456"),
        CountryCode("EE", "Estonia", "+372", "5123 4567"),
        CountryCode("SZ", "Eswatini", "+268", "7612 3456"),
        CountryCode("ET", "Ethiopia", "+251", "91 123 4567"),
        CountryCode("FK", "Falkland Islands", "+500", "51234"),
        CountryCode("FO", "Faroe Islands", "+298", "211234"),
        CountryCode("FJ", "Fiji", "+679", "701 2345"),
        CountryCode("FI", "Finland", "+358", "41 2345678"),
        CountryCode("FR", "France", "+33", "6 12 34 56 78"),
        CountryCode("GF", "French Guiana", "+594", "694 20 12 34"),
        CountryCode("PF", "French Polynesia", "+689", "87 12 34 56"),
        CountryCode("GA", "Gabon", "+241", "06 03 12 34"),
        CountryCode("GM", "Gambia", "+220", "301 2345"),
        CountryCode("GE", "Georgia", "+995", "555 12 34 56"),
        CountryCode("DE", "Germany", "+49", "1512 3456789"),
        CountryCode("GH", "Ghana", "+233", "23 123 4567"),
        CountryCode("GI", "Gibraltar", "+350", "57123456"),
        CountryCode("GR", "Greece", "+30", "691 234 5678"),
        CountryCode("GL", "Greenland", "+299", "22 12 34"),
        CountryCode("GD", "Grenada", "+1473", "403 1234"),
        CountryCode("GP", "Guadeloupe", "+590", "690 00 12 34"),
        CountryCode("GU", "Guam", "+1671", "300 1234"),
        CountryCode("GT", "Guatemala", "+502", "5123 4567"),
        CountryCode("GG", "Guernsey", "+44", "7781 123456"),
        CountryCode("GN", "Guinea", "+224", "601 12 34 56"),
        CountryCode("GW", "Guinea-Bissau", "+245", "955 012 345"),
        CountryCode("GY", "Guyana", "+592", "609 1234"),
        CountryCode("HT", "Haiti", "+509", "34 10 1234"),
        CountryCode("HN", "Honduras", "+504", "9123 4567"),
        CountryCode("HK", "Hong Kong", "+852", "5123 4567"),
        CountryCode("HU", "Hungary", "+36", "20 123 4567"),
        CountryCode("IS", "Iceland", "+354", "611 1234"),
        CountryCode("IN", "India", "+91", "98765 43210"),
        CountryCode("ID", "Indonesia", "+62", "812 345 678"),
        CountryCode("IR", "Iran", "+98", "912 345 6789"),
        CountryCode("IQ", "Iraq", "+964", "791 234 5678"),
        CountryCode("IE", "Ireland", "+353", "85 012 3456"),
        CountryCode("IM", "Isle of Man", "+44", "7924 123456"),
        CountryCode("IL", "Israel", "+972", "50 234 5678"),
        CountryCode("IT", "Italy", "+39", "312 345 6789"),
        CountryCode("JM", "Jamaica", "+1876", "210 1234"),
        CountryCode("JP", "Japan", "+81", "90 1234 5678"),
        CountryCode("JE", "Jersey", "+44", "7797 712345"),
        CountryCode("JO", "Jordan", "+962", "7 9012 3456"),
        CountryCode("KZ", "Kazakhstan", "+7", "771 000 9998"),
        CountryCode("KE", "Kenya", "+254", "712 123456"),
        CountryCode("KI", "Kiribati", "+686", "72001234"),
        CountryCode("XK", "Kosovo", "+383", "43 201 234"),
        CountryCode("KW", "Kuwait", "+965", "500 12345"),
        CountryCode("KG", "Kyrgyzstan", "+996", "700 123 456"),
        CountryCode("LA", "Laos", "+856", "20 23 123 456"),
        CountryCode("LV", "Latvia", "+371", "21 234 567"),
        CountryCode("LB", "Lebanon", "+961", "71 123 456"),
        CountryCode("LS", "Lesotho", "+266", "5012 3456"),
        CountryCode("LR", "Liberia", "+231", "77 012 3456"),
        CountryCode("LY", "Libya", "+218", "91 2345678"),
        CountryCode("LI", "Liechtenstein", "+423", "660 234 567"),
        CountryCode("LT", "Lithuania", "+370", "612 34567"),
        CountryCode("LU", "Luxembourg", "+352", "628 123 456"),
        CountryCode("MO", "Macao", "+853", "6612 3456"),
        CountryCode("MG", "Madagascar", "+261", "32 12 345 67"),
        CountryCode("MW", "Malawi", "+265", "991 23 45 67"),
        CountryCode("MY", "Malaysia", "+60", "12 345 6789"),
        CountryCode("MV", "Maldives", "+960", "771 2345"),
        CountryCode("ML", "Mali", "+223", "65 01 23 45"),
        CountryCode("MT", "Malta", "+356", "9696 1234"),
        CountryCode("MH", "Marshall Islands", "+692", "235 1234"),
        CountryCode("MQ", "Martinique", "+596", "696 20 12 34"),
        CountryCode("MR", "Mauritania", "+222", "22 12 34 56"),
        CountryCode("MU", "Mauritius", "+230", "5251 2345"),
        CountryCode("YT", "Mayotte", "+262", "639 01 23 45"),
        CountryCode("MX", "Mexico", "+52", "55 1234 5678"),
        CountryCode("FM", "Micronesia", "+691", "350 1234"),
        CountryCode("MD", "Moldova", "+373", "621 12 345"),
        CountryCode("MC", "Monaco", "+377", "6 12 34 56 78"),
        CountryCode("MN", "Mongolia", "+976", "8812 3456"),
        CountryCode("ME", "Montenegro", "+382", "67 622 901"),
        CountryCode("MS", "Montserrat", "+1664", "492 3456"),
        CountryCode("MA", "Morocco", "+212", "650 123456"),
        CountryCode("MZ", "Mozambique", "+258", "82 123 4567"),
        CountryCode("MM", "Myanmar", "+95", "9 212 3456"),
        CountryCode("NA", "Namibia", "+264", "81 123 4567"),
        CountryCode("NR", "Nauru", "+674", "555 1234"),
        CountryCode("NP", "Nepal", "+977", "984 1234567"),
        CountryCode("NL", "Netherlands", "+31", "6 12345678"),
        CountryCode("NC", "New Caledonia", "+687", "75 12 34"),
        CountryCode("NZ", "New Zealand", "+64", "21 123 4567"),
        CountryCode("NI", "Nicaragua", "+505", "8123 4567"),
        CountryCode("NE", "Niger", "+227", "93 12 34 56"),
        CountryCode("NG", "Nigeria", "+234", "802 123 4567"),
        CountryCode("NU", "Niue", "+683", "888 4012"),
        CountryCode("NF", "Norfolk Island", "+672", "381 234"),
        CountryCode("KP", "North Korea", "+850", "192 123 4567"),
        CountryCode("MK", "North Macedonia", "+389", "72 345 678"),
        CountryCode("MP", "Northern Mariana Islands", "+1670", "234 5678"),
        CountryCode("NO", "Norway", "+47", "406 12 345"),
        CountryCode("OM", "Oman", "+968", "9212 3456"),
        CountryCode("PK", "Pakistan", "+92", "301 2345678"),
        CountryCode("PW", "Palau", "+680", "620 1234"),
        CountryCode("PS", "Palestine", "+970", "59 912 3456"),
        CountryCode("PA", "Panama", "+507", "6123 4567"),
        CountryCode("PG", "Papua New Guinea", "+675", "7012 3456"),
        CountryCode("PY", "Paraguay", "+595", "961 456789"),
        CountryCode("PE", "Peru", "+51", "912 345 678"),
        CountryCode("PH", "Philippines", "+63", "905 123 4567"),
        CountryCode("PL", "Poland", "+48", "512 345 678"),
        CountryCode("PT", "Portugal", "+351", "912 345 678"),
        CountryCode("PR", "Puerto Rico", "+1787", "234 5678"),
        CountryCode("QA", "Qatar", "+974", "3312 3456"),
        CountryCode("RE", "Réunion", "+262", "692 12 34 56"),
        CountryCode("RO", "Romania", "+40", "712 034 567"),
        CountryCode("RU", "Russia", "+7", "912 345 67 89"),
        CountryCode("RW", "Rwanda", "+250", "720 123 456"),
        CountryCode("BL", "Saint Barthélemy", "+590", "690 00 12 34"),
        CountryCode("SH", "Saint Helena", "+290", "51234"),
        CountryCode("KN", "Saint Kitts and Nevis", "+1869", "765 2917"),
        CountryCode("LC", "Saint Lucia", "+1758", "284 5678"),
        CountryCode("MF", "Saint Martin", "+590", "690 00 12 34"),
        CountryCode("PM", "Saint Pierre and Miquelon", "+508", "55 12 34"),
        CountryCode("VC", "Saint Vincent and the Grenadines", "+1784", "430 1234"),
        CountryCode("WS", "Samoa", "+685", "72 12345"),
        CountryCode("SM", "San Marino", "+378", "66 66 12 12"),
        CountryCode("ST", "São Tomé and Príncipe", "+239", "981 2345"),
        CountryCode("SA", "Saudi Arabia", "+966", "51 234 5678"),
        CountryCode("SN", "Senegal", "+221", "70 123 45 67"),
        CountryCode("RS", "Serbia", "+381", "60 1234567"),
        CountryCode("SC", "Seychelles", "+248", "2 510 123"),
        CountryCode("SL", "Sierra Leone", "+232", "25 123456"),
        CountryCode("SG", "Singapore", "+65", "8123 4567"),
        CountryCode("SX", "Sint Maarten", "+1721", "520 5678"),
        CountryCode("SK", "Slovakia", "+421", "912 123 456"),
        CountryCode("SI", "Slovenia", "+386", "31 234 567"),
        CountryCode("SB", "Solomon Islands", "+677", "74 21234"),
        CountryCode("SO", "Somalia", "+252", "7 1123456"),
        CountryCode("ZA", "South Africa", "+27", "71 123 4567"),
        CountryCode("KR", "South Korea", "+82", "10 0000 0000"),
        CountryCode("SS", "South Sudan", "+211", "977 123 456"),
        CountryCode("ES", "Spain", "+34", "612 34 56 78"),
        CountryCode("LK", "Sri Lanka", "+94", "71 234 5678"),
        CountryCode("SD", "Sudan", "+249", "91 123 1234"),
        CountryCode("SR", "Suriname", "+597", "741 2345"),
        CountryCode("SJ", "Svalbard and Jan Mayen", "+47", "412 34 567"),
        CountryCode("SE", "Sweden", "+46", "70 123 45 67"),
        CountryCode("CH", "Switzerland", "+41", "78 123 45 67"),
        CountryCode("SY", "Syria", "+963", "944 567 890"),
        CountryCode("TW", "Taiwan", "+886", "912 345 678"),
        CountryCode("TJ", "Tajikistan", "+992", "91 712 3456"),
        CountryCode("TZ", "Tanzania", "+255", "621 234 567"),
        CountryCode("TH", "Thailand", "+66", "81 234 5678"),
        CountryCode("TL", "Timor-Leste", "+670", "7721 2345"),
        CountryCode("TG", "Togo", "+228", "90 11 23 45"),
        CountryCode("TK", "Tokelau", "+690", "7290"),
        CountryCode("TO", "Tonga", "+676", "771 5123"),
        CountryCode("TT", "Trinidad and Tobago", "+1868", "291 1234"),
        CountryCode("TN", "Tunisia", "+216", "20 123 456"),
        CountryCode("TR", "Türkiye", "+90", "501 234 56 78"),
        CountryCode("TM", "Turkmenistan", "+993", "66 123456"),
        CountryCode("TC", "Turks and Caicos Islands", "+1649", "231 1234"),
        CountryCode("TV", "Tuvalu", "+688", "901234"),
        CountryCode("UG", "Uganda", "+256", "712 345678"),
        CountryCode("UA", "Ukraine", "+380", "50 123 4567"),
        CountryCode("AE", "United Arab Emirates", "+971", "50 123 4567"),
        CountryCode("GB", "United Kingdom", "+44", "7400 123456"),
        CountryCode("US", "United States", "+1", "201 555 0123"),
        CountryCode("UY", "Uruguay", "+598", "94 231 234"),
        CountryCode("UZ", "Uzbekistan", "+998", "91 234 56 78"),
        CountryCode("VU", "Vanuatu", "+678", "591 2345"),
        CountryCode("VA", "Vatican City", "+39", "312 345 6789"),
        CountryCode("VE", "Venezuela", "+58", "412 1234567"),
        CountryCode("VN", "Vietnam", "+84", "91 234 56 78"),
        CountryCode("VI", "US Virgin Islands", "+1340", "642 1234"),
        CountryCode("WF", "Wallis and Futuna", "+681", "50 12 34"),
        CountryCode("EH", "Western Sahara", "+212", "650 123456"),
        CountryCode("YE", "Yemen", "+967", "712 345 678"),
        CountryCode("ZM", "Zambia", "+260", "95 5123456"),
        CountryCode("ZW", "Zimbabwe", "+263", "71 234 5678")
    )

    private val trunkZeroPreservedIsos = setOf("IT", "VA")

    fun defaultCountry(): CountryCode {
        val localeIso = Locale.getDefault().country.uppercase(Locale.US)
        return all.firstOrNull { it.iso == localeIso }
            ?: all.first { it.iso == "US" }
    }

    fun filter(query: String): List<CountryCode> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return all
        val lower = trimmed.lowercase(Locale.US)
        val digitsOnly = trimmed.filter { it.isDigit() }
        return all.filter { country ->
            country.name.lowercase(Locale.US).contains(lower) ||
                country.iso.lowercase(Locale.US).contains(lower) ||
                country.dialCode.contains(trimmed) ||
                (digitsOnly.isNotEmpty() && country.dialDigits.startsWith(digitsOnly))
        }
    }

    /**
     * Formats local subscriber digits together with a selected country calling code into
     * canonical ITU-T E.164 format (`+<country><subscriber>`).
     * Strips formatting punctuation and removes a single leading trunk `0` for countries
     * where it is omitted in international dialing (e.g., UK 07400 -> +447400, PK 0301 -> +92301).
     */
    fun toE164(country: CountryCode, rawLocalInput: String): String {
        val digits = rawLocalInput.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        val subscriber = if (
            digits.length > 4 &&
            digits.startsWith("0") &&
            country.iso !in trunkZeroPreservedIsos
        ) {
            digits.drop(1)
        } else {
            digits
        }
        return "${country.dialCode}$subscriber"
    }

    /**
     * Validates an E.164 phone number (ITU-T E.164 allows up to 15 digits after '+',
     * and real mobile/landline numbers globally have at least 7 total digits).
     */
    fun isValidE164(e164: String): Boolean {
        if (!e164.startsWith("+")) return false
        val digits = e164.drop(1)
        return digits.length in 7..15 && digits.all { it.isDigit() }
    }

    /** Returns a friendly spaced display string for confirmation (e.g. "+92 3012345678"). */
    fun formatDisplay(country: CountryCode, rawLocalInput: String): String {
        val e164 = toE164(country, rawLocalInput)
        if (e164.isEmpty()) return country.dialCode
        val rest = e164.removePrefix(country.dialCode)
        return if (rest.isEmpty()) country.dialCode else "${country.dialCode} $rest"
    }
}

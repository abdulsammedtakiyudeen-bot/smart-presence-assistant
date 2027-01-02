package com.takiyudeen.smartpresenceassistant

import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

data class CountryInfo(
    val region: String,
    val name: String,
    val callingCode: Int,
    val flag: String
)

private val sovereignCountryRegions = """
AF AL DZ AD AO AG AR AM AU AT AZ BS BH BD BB BY BE BZ BJ BT BO BA BW BR BN BG BF BI CV KH CM CA CF TD CL CN CO KM CG CD CR CI HR CU CY CZ DK DJ DM DO EC EG SV GQ ER EE SZ ET FJ FI FR GA GM GE DE GH GR GD GT GN GW GY HT HN HU IS IN ID IR IQ IE IL IT JM JP JO KZ KE KI KR KW KG LA LV LB LS LR LY LI LT LU MG MW MY MV ML MT MH MR MU MX FM MD MC MN ME MA MZ MM NA NR NP NL NZ NI NE NG MK NO KP OM PK PW PA PG PY PE PH PL PT QA RO RU RW KN LC VC WS SM ST SA SN RS SC SL SG SK SI SB SO ZA SS ES LK SD SR SE CH SY TJ TZ TH TL TG TO TT TN TR TM TV UG UA AE GB US UY UZ VU VE VN YE ZM ZW VA PS
""".trim().split(Regex("\\s+")).toSet()

fun supportedCountries(): List<CountryInfo> {
    val phoneUtil = PhoneNumberUtil.getInstance()
    return sovereignCountryRegions.mapNotNull { region ->
        val callingCode = phoneUtil.getCountryCodeForRegion(region)
        if (callingCode <= 0) return@mapNotNull null
        val name = Locale("", region).getDisplayCountry(Locale.ENGLISH)
        if (name.isBlank()) return@mapNotNull null
        CountryInfo(region, name, callingCode, countryFlag(region))
    }.sortedBy { it.name }
}

fun countryFlag(region: String): String {
    val upper = region.uppercase(Locale.ROOT)
    if (upper.length != 2) return "🌐"
    return upper.map { char -> String(Character.toChars(0x1F1E6 + (char.code - 'A'.code))) }.joinToString("")
}

fun inferCountryRegion(phone: String, countryName: String): String {
    val all = supportedCountries()
    val byName = all.firstOrNull { it.name.equals(countryName, ignoreCase = true) }?.region
    val normalized = phone.filter { it.isDigit() }
    if (phone.trim().startsWith("+")) {
        return all.filter { normalized.startsWith(it.callingCode.toString()) }
            .maxByOrNull { it.callingCode.toString().length }?.region ?: byName ?: "GH"
    }
    return byName ?: "GH"
}

fun formatInternationalNumber(phone: String, region: String): String {
    val raw = phone.trim()
    if (raw.isBlank()) return ""
    if (raw.startsWith("+")) return "+" + raw.drop(1).filter { it.isDigit() }
    val country = supportedCountries().firstOrNull { it.region == region } ?: supportedCountries().first { it.region == "GH" }
    return "+${country.callingCode}" + raw.filter { it.isDigit() }.trimStart('0')
}

fun phoneNationalPart(phone: String, region: String): String {
    val raw = phone.trim()
    if (!raw.startsWith("+")) return raw
    val country = supportedCountries().firstOrNull { it.region == region } ?: return raw
    val digits = raw.drop(1).filter { it.isDigit() }
    return digits.removePrefix(country.callingCode.toString())
}

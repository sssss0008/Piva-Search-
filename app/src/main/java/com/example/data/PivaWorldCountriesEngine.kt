package com.example.data

import com.example.data.remote.PivaLiveWebSearchCrawler
import java.util.Locale

/**
 * Global 195-Country & Localized 700-Category Search Index Engine.
 *
 * Provides:
 * - All 195 UN-recognized countries of the world (193 member states + Vatican City + Palestine)
 *   plus the "ALL" (Global) default selector.
 * - Authentic flag emoji, ISO-2 code, continent, primary language, ccTLD, DuckDuckGo region code,
 *   and Google News `gl`/`hl` locale parameters for every country.
 * - Curated local high-authority portals (Government, National News, Finance/Markets, Blogs/Nature,
 *   Shopping/Classifieds, Education, Tech/Social) for major & regional countries, plus dynamic
 *   localized portal synthesis across all 700+ categories from [PivaMasterDirectoryEngine] so every
 *   country surfaces relevant local information when selected!
 */
object PivaWorldCountriesEngine {

    data class LocalPortalSeed(
        val brandName: String,
        val domain: String,
        val categoryLabel: String,
        val categoryKeywords: String,
        val url: String = "https://$domain"
    )

    data class WorldCountrySpec(
        val isoCode: String,          // "ALL" for Global, or ISO-3166-1 alpha-2 e.g. "NP", "IN", "US"
        val name: String,
        val flagEmoji: String,
        val continent: String,
        val ccTld: String,            // e.g. ".np", ".in", ".co.uk", ".com"
        val languageCode: String,     // e.g. "en", "ne", "hi", "fr", "es", "ja"
        val ddgRegionCode: String,    // e.g. "wt-wt", "in-en", "us-en", "uk-en"
        val googleNewsGl: String,     // e.g. "US", "NP", "IN", "GB"
        val googleNewsHl: String,     // e.g. "en-US", "en-IN", "fr-FR"
        val mappedRegion: SearchRegionFilter,
        val localPortals: List<LocalPortalSeed> = emptyList()
    ) {
        val displayPillLabel: String
            get() = if (isoCode == "ALL") "$flagEmoji Global" else "$flagEmoji $name"

        val isGlobal: Boolean
            get() = isoCode == "ALL"
    }

    val GLOBAL_COUNTRY = WorldCountrySpec(
        isoCode = "ALL",
        name = "Global",
        flagEmoji = "🌐",
        continent = "Worldwide",
        ccTld = ".com",
        languageCode = "en",
        ddgRegionCode = "wt-wt",
        googleNewsGl = "US",
        googleNewsHl = "en-US",
        mappedRegion = SearchRegionFilter.GLOBAL
    )

    @Volatile
    private var activeCountry: WorldCountrySpec = GLOBAL_COUNTRY

    fun getActiveCountry(): WorldCountrySpec = activeCountry

    fun setActiveCountryByCode(isoCode: String): WorldCountrySpec {
        val found = findByCode(isoCode) ?: GLOBAL_COUNTRY
        activeCountry = found
        PivaGlobalTopSitesRegistry.setDefaultRegionPriority(found.mappedRegion)
        return found
    }

    fun setActiveCountry(country: WorldCountrySpec) {
        activeCountry = country
        PivaGlobalTopSitesRegistry.setDefaultRegionPriority(country.mappedRegion)
    }

    /**
     * Converts a 2-letter ISO country code into its Unicode Regional Indicator flag emoji.
     */
    fun isoToFlagEmoji(isoCode: String): String {
        val clean = isoCode.trim().uppercase(Locale.US)
        if (clean == "ALL" || clean.length != 2) return "🌐"
        val first = Character.codePointAt(clean, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(clean, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    /**
     * Rich curated local high-authority websites per country across Government, News, Finance,
     * Shopping, Education, Nature/Gardening, Blogs, Tech, Travel, and Local Services.
     */
    private val CURATED_LOCAL_PORTALS: Map<String, List<LocalPortalSeed>> = mapOf(
        "NP" to listOf(
            LocalPortalSeed("Government of Nepal", "nepal.gov.np", "Government", "government ministry nepal official public service"),
            LocalPortalSeed("Nepal Rastra Bank", "nrb.org.np", "Finance & Banking", "finance central bank economy debt forex nepal"),
            LocalPortalSeed("Ministry of Finance Nepal", "mof.gov.np", "Finance & Budget", "budget debt tax economy finance nepal government"),
            LocalPortalSeed("Public Service Commission (Loksewa)", "psc.gov.np", "Government & Careers", "loksewa government jobs exams notice nepal"),
            LocalPortalSeed("National Statistics Office Nepal", "nsonepal.gov.np", "Information & Data", "statistics census data population economy nepal"),
            LocalPortalSeed("The Kathmandu Post", "kathmandupost.com", "News", "news today politics economy nepal kathmandu"),
            LocalPortalSeed("OnlineKhabar", "onlinekhabar.com", "News", "news nepal breaking politics business sports blog"),
            LocalPortalSeed("Setopati", "setopati.com", "News", "news analysis opinion nepal politics society"),
            LocalPortalSeed("ekantipur", "ekantipur.com", "News", "news nepal daily national world business"),
            LocalPortalSeed("Ratopati", "ratopati.com", "News", "news nepal politics national updates"),
            LocalPortalSeed("ShareSansar", "sharesansar.com", "Finance & Markets", "finance stock market nepse ipo investing banking"),
            LocalPortalSeed("Merolagani", "merolagani.com", "Finance & Markets", "finance share market nepse investment economy"),
            LocalPortalSeed("NEPSE Nepal Stock Exchange", "nepalstock.com.np", "Finance & Markets", "nepse stock exchange shares finance nepal"),
            LocalPortalSeed("Tribhuvan University", "tu.edu.np", "Education & Students", "university education student exam results admission nepal"),
            LocalPortalSeed("Kathmandu University", "ku.edu.np", "Education & Students", "university engineering medicine student courses nepal"),
            LocalPortalSeed("NEB National Examinations Board", "neb.gov.np", "Education & Students", "neb see plus two exam results student curriculum nepal"),
            LocalPortalSeed("Edusanjal Nepal", "edusanjal.com", "Education & Students", "colleges scholarships student results courses nepal"),
            LocalPortalSeed("Ministry of Education Nepal", "moest.gov.np", "Education & Government", "education scholarships schools university nepal"),
            LocalPortalSeed("Daraz Nepal", "daraz.com.np", "Shopping", "shopping online store electronics fashion gardening"),
            LocalPortalSeed("Hamrobazar", "hamrobazar.com", "Marketplace", "classifieds marketplace buy sell cars real estate"),
            LocalPortalSeed("Nepal Tourism Board", "ntb.gov.np", "Information & Travel", "nature trekking himalaya travel tourism national parks"),
            LocalPortalSeed("NARC Nepal Agriculture", "narc.gov.np", "Science & Agriculture", "gardening farming agriculture seeds plants crops nepal")
        ),
        "IN" to listOf(
            LocalPortalSeed("National Portal of India", "india.gov.in", "Government", "government india official schemes citizen services"),
            LocalPortalSeed("Reserve Bank of India", "rbi.org.in", "Finance & Banking", "finance bank economy debt inflation monetary policy"),
            LocalPortalSeed("NSE India", "nseindia.com", "Finance & Markets", "nifty stock market finance equities trading india"),
            LocalPortalSeed("The Hindu", "thehindu.com", "News", "news india national world editorial science"),
            LocalPortalSeed("The Times of India", "timesofindia.indiatimes.com", "News", "news india breaking city sports entertainment"),
            LocalPortalSeed("Indian Express", "indianexpress.com", "News", "news india politics explained economy"),
            LocalPortalSeed("Moneycontrol", "moneycontrol.com", "Finance & Markets", "finance stocks sensex nifty mutual funds economy"),
            LocalPortalSeed("LiveMint", "livemint.com", "Finance & Business", "business finance startups technology markets"),
            LocalPortalSeed("NDTV", "ndtv.com", "News", "news breaking india live video tech"),
            LocalPortalSeed("NCERT Education Portal", "ncert.nic.in", "Education & Students", "ncert textbooks syllabus student schools education india"),
            LocalPortalSeed("CBSE Academic & Results", "cbse.gov.in", "Education & Students", "cbse board exam results student curriculum india"),
            LocalPortalSeed("SWAYAM National Learning", "swayam.gov.in", "Education & Students", "free online courses university student certification india"),
            LocalPortalSeed("IIT Bombay", "iitb.ac.in", "Education & Research", "iit engineering research student admissions india"),
            LocalPortalSeed("Press Information Bureau India", "pib.gov.in", "Information & Official", "government press releases official information india"),
            LocalPortalSeed("Flipkart", "flipkart.com", "Shopping", "shopping ecommerce electronics home garden"),
            LocalPortalSeed("Amazon India", "amazon.in", "Shopping", "shopping books electronics gardening home"),
            LocalPortalSeed("ISRO", "isro.gov.in", "Science & Space", "space science satellites technology research"),
            LocalPortalSeed("The Better India", "thebetterindia.com", "Information & Nature", "blogs nature gardening sustainability organic farming"),
            LocalPortalSeed("GeeksforGeeks", "geeksforgeeks.org", "Education & Coding", "coding programming computer science student tutorials")
        ),
        "US" to listOf(
            LocalPortalSeed("USA.gov", "usa.gov", "Government", "government official federal citizen services benefits"),
            LocalPortalSeed("Federal Reserve", "federalreserve.gov", "Finance & Banking", "finance economy debt interest rates banking"),
            LocalPortalSeed("U.S. Bureau of Labor Statistics", "bls.gov", "Information & Data", "jobs inflation wages economy statistics data"),
            LocalPortalSeed("SEC EDGAR", "sec.gov", "Finance & Markets", "stocks filings finance corporations markets usa"),
            LocalPortalSeed("NPR", "npr.org", "News", "news journalism culture podcasts radio science"),
            LocalPortalSeed("Associated Press", "apnews.com", "News", "news breaking world politics business"),
            LocalPortalSeed("CNBC", "cnbc.com", "Finance & Markets", "finance stocks markets investing economy"),
            LocalPortalSeed("Investopedia", "investopedia.com", "Finance & Education", "finance investing debt credit dictionary guide"),
            LocalPortalSeed("Khan Academy", "khanacademy.org", "Education & Students", "free education math science student courses lessons"),
            LocalPortalSeed("MIT OpenCourseWare", "ocw.mit.edu", "Education & Students", "university courses lectures computer science engineering student"),
            LocalPortalSeed("Federal Student Aid", "studentaid.gov", "Education & Students", "fafsa scholarships grants college student aid usa"),
            LocalPortalSeed("National Park Service", "nps.gov", "Information & Nature", "nature parks wildlife hiking conservation"),
            LocalPortalSeed("Old Farmer's Almanac", "almanac.com", "Information & Gardening", "gardening planting vegetables flowers weather blog"),
            LocalPortalSeed("NASA", "nasa.gov", "Science & Space", "space science earth climate astronomy"),
            LocalPortalSeed("Mayo Clinic", "mayoclinic.org", "Health & Information", "health medical symptoms treatment wellness")
        ),
        "GB" to listOf(
            LocalPortalSeed("GOV.UK", "gov.uk", "Government", "government uk official services tax visas"),
            LocalPortalSeed("BBC News", "bbc.co.uk", "News", "news uk world business tech science sport"),
            LocalPortalSeed("The Guardian", "theguardian.com", "News", "news world uk environment culture blogs"),
            LocalPortalSeed("Bank of England", "bankofengland.co.uk", "Finance & Banking", "finance economy inflation interest rates banking"),
            LocalPortalSeed("Financial Times", "ft.com", "Finance & Markets", "finance markets global business investing"),
            LocalPortalSeed("Office for National Statistics", "ons.gov.uk", "Information & Data", "uk census economy population statistics data"),
            LocalPortalSeed("UCAS Student Admissions", "ucas.com", "Education & Students", "uk universities student courses admissions degrees"),
            LocalPortalSeed("BBC Bitesize", "bbc.co.uk/bitesize", "Education & Students", "gcse study guides revision student learning uk"),
            LocalPortalSeed("University of Oxford", "ox.ac.uk", "Education & Research", "university research courses admissions uk"),
            LocalPortalSeed("Royal Horticultural Society", "rhs.org.uk", "Information & Gardening", "gardening plants flowers horticulture lawn trees"),
            LocalPortalSeed("NHS", "nhs.uk", "Health & Information", "health medical conditions medicines uk"),
            LocalPortalSeed("Sky News", "news.sky.com", "News", "news breaking uk world sports")
        ),
        "CA" to listOf(
            LocalPortalSeed("Canada.ca", "canada.ca", "Government", "government canada immigration tax services"),
            LocalPortalSeed("Statistics Canada", "statcan.gc.ca", "Information & Data", "statistics census economy data canada"),
            LocalPortalSeed("CBC News", "cbc.ca", "News", "news canada national local podcasts"),
            LocalPortalSeed("The Globe and Mail", "theglobeandmail.com", "News & Finance", "news business finance investing canada"),
            LocalPortalSeed("Bank of Canada", "bankofcanada.ca", "Finance & Banking", "finance economy interest rates inflation"),
            LocalPortalSeed("University of Toronto", "utoronto.ca", "Education & Students", "university courses student admissions research canada"),
            LocalPortalSeed("EduCanada", "educanada.ca", "Education & Students", "study in canada scholarships student visas universities"),
            LocalPortalSeed("Parks Canada", "parks.canada.ca", "Information & Travel", "nature national parks wildlife camping")
        ),
        "AU" to listOf(
            LocalPortalSeed("Australia.gov.au", "australia.gov.au", "Government & Official", "government australia public services"),
            LocalPortalSeed("ABC News Australia", "abc.net.au", "News & Media", "news australia science gardening radio"),
            LocalPortalSeed("Sydney Morning Herald", "smh.com.au", "News & Business", "news business politics lifestyle australia"),
            LocalPortalSeed("Reserve Bank of Australia", "rba.gov.au", "Finance & Economy", "finance banking economy cash rate"),
            LocalPortalSeed("Gardening Australia", "abc.net.au/gardening", "Gardening & Nature", "gardening plants native flora compost")
        ),
        "JP" to listOf(
            LocalPortalSeed("e-Gov Japan", "e-gov.go.jp", "Government & Official", "government japan official public services"),
            LocalPortalSeed("NHK World Japan", "www3.nhk.or.jp", "News & Media", "news japan asia business culture weather"),
            LocalPortalSeed("Nikkei Asia", "asia.nikkei.com", "Finance & Business", "finance markets economy tech asia japan"),
            LocalPortalSeed("The Japan Times", "japantimes.co.jp", "News & Opinion", "news japan politics society lifestyle"),
            LocalPortalSeed("Rakuten Japan", "rakuten.co.jp", "Shopping & Services", "shopping ecommerce travel finance")
        ),
        "DE" to listOf(
            LocalPortalSeed("Bund.de", "bund.de", "Government & Official", "government germany official services"),
            LocalPortalSeed("Deutsche Welle", "dw.com", "News & World", "news germany europe world business science"),
            LocalPortalSeed("Der Spiegel", "spiegel.de", "News & Analysis", "news politics economy tech culture"),
            LocalPortalSeed("Bundesbank", "bundesbank.de", "Finance & Banking", "finance economy central bank euro"),
            LocalPortalSeed("Mein schöner Garten", "mein-schoener-garten.de", "Gardening & Nature", "gardening plants nature flowers blog")
        ),
        "FR" to listOf(
            LocalPortalSeed("Service-Public.fr", "service-public.fr", "Government & Official", "government france official administrative services"),
            LocalPortalSeed("France 24", "france24.com", "News & World", "news france world economy culture"),
            LocalPortalSeed("Le Monde", "lemonde.fr", "News & Journalism", "news france politics international science"),
            LocalPortalSeed("Banque de France", "banque-france.fr", "Finance & Economy", "finance economy banking euro"),
            LocalPortalSeed("Rustica", "rustica.fr", "Gardening & Nature", "gardening potager plants nature")
        ),
        "CN" to listOf(
            LocalPortalSeed("Gov.cn", "english.www.gov.cn", "Government & Official", "government china official policy"),
            LocalPortalSeed("South China Morning Post", "scmp.com", "News & Business", "news china asia tech economy"),
            LocalPortalSeed("Caixin Global", "caixinglobal.com", "Finance & Business", "finance markets china economy tech"),
            LocalPortalSeed("Xinhua News", "english.news.cn", "News & World", "news china world science")
        ),
        "KR" to listOf(
            LocalPortalSeed("Korea.net", "korea.net", "Government & Culture", "government korea culture tourism"),
            LocalPortalSeed("Yonhap News", "en.yna.co.kr", "News & Media", "news korea politics economy tech"),
            LocalPortalSeed("The Korea Herald", "koreaherald.com", "News & Business", "news business kpop tech korea"),
            LocalPortalSeed("Bank of Korea", "bok.or.kr", "Finance & Economy", "finance banking economy korea")
        ),
        "SG" to listOf(
            LocalPortalSeed("Gov.sg", "gov.sg", "Government & Official", "government singapore official services"),
            LocalPortalSeed("The Straits Times", "straitstimes.com", "News & Media", "news singapore asia business lifestyle"),
            LocalPortalSeed("Channel NewsAsia", "channelnewsasia.com", "News & Business", "news asia business finance tech"),
            LocalPortalSeed("NParks Singapore", "nparks.gov.sg", "Nature & Gardening", "nature parks gardening flora biodiversity")
        ),
        "AE" to listOf(
            LocalPortalSeed("U.ae Government", "u.ae", "Government & Official", "government uae dubai official services"),
            LocalPortalSeed("Gulf News", "gulfnews.com", "News & Business", "news uae dubai business gold real estate"),
            LocalPortalSeed("Khaleej Times", "khaleejtimes.com", "News & Media", "news dubai uae finance tech"),
            LocalPortalSeed("The National UAE", "thenationalnews.com", "News & World", "news middle east business culture")
        ),
        "BR" to listOf(
            LocalPortalSeed("Gov.br", "gov.br", "Government & Official", "government brazil official services"),
            LocalPortalSeed("G1 Globo", "g1.globo.com", "News & Media", "news brazil politics economy sports"),
            LocalPortalSeed("Folha de S.Paulo", "folha.uol.com.br", "News & Opinion", "news brazil business culture"),
            LocalPortalSeed("Banco Central do Brasil", "bcb.gov.br", "Finance & Economy", "finance banking economy brazil")
        ),
        "PK" to listOf(
            LocalPortalSeed("Pakistan.gov.pk", "pakistan.gov.pk", "Government & Official", "government pakistan official services"),
            LocalPortalSeed("Dawn News", "dawn.com", "News & Journalism", "news pakistan business politics sports"),
            LocalPortalSeed("Geo News", "geo.tv", "News & Media", "news pakistan breaking cricket"),
            LocalPortalSeed("State Bank of Pakistan", "sbp.org.pk", "Finance & Banking", "finance banking economy debt pakistan")
        ),
        "BD" to listOf(
            LocalPortalSeed("Bangladesh.gov.bd", "bangladesh.gov.bd", "Government & Official", "government bangladesh official services"),
            LocalPortalSeed("The Daily Star", "thedailystar.net", "News & Journalism", "news bangladesh business opinion tech"),
            LocalPortalSeed("Prothom Alo", "en.prothomalo.com", "News & Media", "news bangladesh sports lifestyle"),
            LocalPortalSeed("Bangladesh Bank", "bb.org.bd", "Finance & Banking", "finance banking economy bangladesh")
        ),
        "LK" to listOf(
            LocalPortalSeed("Gov.lk", "gov.lk", "Government & Official", "government sri lanka official services"),
            LocalPortalSeed("Daily Mirror LK", "dailymirror.lk", "News & Media", "news sri lanka business sports"),
            LocalPortalSeed("Central Bank of Sri Lanka", "cbsl.gov.lk", "Finance & Economy", "finance economy debt banking")
        ),
        "ZA" to listOf(
            LocalPortalSeed("Gov.za", "gov.za", "Government & Official", "government south africa official services"),
            LocalPortalSeed("News24", "news24.com", "News & Media", "news south africa business sport"),
            LocalPortalSeed("Daily Maverick", "dailymaverick.co.za", "News & Investigation", "news analysis economy environment"),
            LocalPortalSeed("SANBI Nature & Gardens", "sanbi.org", "Nature & Gardening", "nature botanical gardens plants wildlife")
        ),
        "NG" to listOf(
            LocalPortalSeed("Nigeria.gov.ng", "nigeria.gov.ng", "Government & Official", "government nigeria official services"),
            LocalPortalSeed("Punch Nigeria", "punchng.com", "News & Media", "news nigeria business sports tech"),
            LocalPortalSeed("Premium Times", "premiumtimesng.com", "News & Journalism", "news nigeria politics economy"),
            LocalPortalSeed("Central Bank of Nigeria", "cbn.gov.ng", "Finance & Economy", "finance banking economy nigeria")
        ),
        "KE" to listOf(
            LocalPortalSeed("eCitizen Kenya", "ecitizen.go.ke", "Government & Official", "government kenya citizen services"),
            LocalPortalSeed("Nation Africa", "nation.africa", "News & Business", "news kenya east africa business"),
            LocalPortalSeed("Business Daily Africa", "businessdailyafrica.com", "Finance & Markets", "finance markets economy kenya")
        ),
        "ES" to listOf(
            LocalPortalSeed("Administracion.gob.es", "administracion.gob.es", "Government & Official", "government spain official services"),
            LocalPortalSeed("El País", "elpais.com", "News & World", "news spain europe latin america culture"),
            LocalPortalSeed("Banco de España", "bde.es", "Finance & Economy", "finance economy banking spain")
        ),
        "IT" to listOf(
            LocalPortalSeed("Governo.it", "governo.it", "Government & Official", "government italy official services"),
            LocalPortalSeed("ANSA", "ansa.it", "News & Wire", "news italy world economy culture"),
            LocalPortalSeed("Corriere della Sera", "corriere.it", "News & Journalism", "news italy politics business")
        ),
        "NL" to listOf(
            LocalPortalSeed("Government.nl", "government.nl", "Government & Official", "government netherlands official services"),
            LocalPortalSeed("NOS Nieuws", "nos.nl", "News & Media", "news netherlands weather sport"),
            LocalPortalSeed("NL Times", "nltimes.nl", "News & Business", "news netherlands business tech")
        ),
        "MX" to listOf(
            LocalPortalSeed("Gob.mx", "gob.mx", "Government & Official", "government mexico official services"),
            LocalPortalSeed("El Universal", "eluniversal.com.mx", "News & Media", "news mexico economy culture"),
            LocalPortalSeed("Banxico", "banxico.org.mx", "Finance & Economy", "finance banking economy mexico")
        ),
        "ID" to listOf(
            LocalPortalSeed("Indonesia.go.id", "indonesia.go.id", "Government & Official", "government indonesia official services"),
            LocalPortalSeed("The Jakarta Post", "thejakartapost.com", "News & Business", "news indonesia asean business"),
            LocalPortalSeed("Kompas", "kompas.com", "News & Media", "news indonesia tech finance")
        ),
        "PH" to listOf(
            LocalPortalSeed("Gov.ph", "gov.ph", "Government & Official", "government philippines official services"),
            LocalPortalSeed("Inquirer.net", "inquirer.net", "News & Media", "news philippines business lifestyle"),
            LocalPortalSeed("Rappler", "rappler.com", "News & Journalism", "news philippines tech civic")
        ),
        "MY" to listOf(
            LocalPortalSeed("Malaysia.gov.my", "malaysia.gov.my", "Government & Official", "government malaysia official services"),
            LocalPortalSeed("The Star Malaysia", "thestar.com.my", "News & Business", "news malaysia business tech"),
            LocalPortalSeed("Bank Negara Malaysia", "bnm.gov.my", "Finance & Economy", "finance banking economy malaysia")
        ),
        "TH" to listOf(
            LocalPortalSeed("Thaigov.go.th", "thaigov.go.th", "Government & Official", "government thailand official"),
            LocalPortalSeed("Bangkok Post", "bangkokpost.com", "News & Business", "news thailand business travel"),
            LocalPortalSeed("Tourism Thailand", "tourismthailand.org", "Nature & Travel", "travel nature beaches culture")
        ),
        "VN" to listOf(
            LocalPortalSeed("Chinhphu.vn", "en.baochinhphu.vn", "Government & Official", "government vietnam official"),
            LocalPortalSeed("VnExpress International", "e.vnexpress.net", "News & Business", "news vietnam business travel tech")
        ),
        "NZ" to listOf(
            LocalPortalSeed("Govt.nz", "govt.nz", "Government & Official", "government new zealand official services"),
            LocalPortalSeed("RNZ News", "rnz.co.nz", "News & Radio", "news new zealand pacific business"),
            LocalPortalSeed("DOC New Zealand", "doc.govt.nz", "Nature & Outdoors", "nature hiking parks conservation")
        ),
        "SA" to listOf(
            LocalPortalSeed("My.gov.sa", "my.gov.sa", "Government & Official", "government saudi arabia services"),
            LocalPortalSeed("Arab News", "arabnews.com", "News & Business", "news saudi middle east economy")
        ),
        "TR" to listOf(
            LocalPortalSeed("Turkiye.gov.tr", "turkiye.gov.tr", "Government & Official", "government turkey official services"),
            LocalPortalSeed("Hurriyet Daily News", "hurriyetdailynews.com", "News & Business", "news turkey economy culture")
        ),
        "CH" to listOf(
            LocalPortalSeed("Admin.ch", "admin.ch", "Government & Official", "government switzerland official services"),
            LocalPortalSeed("SWI swissinfo.ch", "swissinfo.ch", "News & Finance", "news switzerland finance science")
        ),
        "SE" to listOf(
            LocalPortalSeed("Government.se", "government.se", "Government & Official", "government sweden official"),
            LocalPortalSeed("The Local Sweden", "thelocal.se", "News & Living", "news sweden business culture")
        ),
        "NO" to listOf(
            LocalPortalSeed("Regjeringen.no", "regjeringen.no", "Government & Official", "government norway official"),
            LocalPortalSeed("NRK", "nrk.no", "News & Media", "news norway weather nature")
        ),
        "IE" to listOf(
            LocalPortalSeed("Gov.ie", "gov.ie", "Government & Official", "government ireland official services"),
            LocalPortalSeed("RTE News", "rte.ie", "News & Media", "news ireland sport business"),
            LocalPortalSeed("The Irish Times", "irishtimes.com", "News & Analysis", "news ireland business culture")
        ),
        "PL" to listOf(
            LocalPortalSeed("Gov.pl", "gov.pl", "Government & Official", "government poland official services"),
            LocalPortalSeed("Notes from Poland", "notesfrompoland.com", "News & Society", "news poland economy politics")
        ),
        "AR" to listOf(
            LocalPortalSeed("Argentina.gob.ar", "argentina.gob.ar", "Government & Official", "government argentina official"),
            LocalPortalSeed("Buenos Aires Times", "batimes.com.ar", "News & Business", "news argentina economy culture")
        ),
        "EG" to listOf(
            LocalPortalSeed("Egypt.gov.eg", "egypt.gov.eg", "Government & Official", "government egypt official"),
            LocalPortalSeed("Ahram Online", "english.ahram.org.eg", "News & Culture", "news egypt economy heritage")
        ),
        "IL" to listOf(
            LocalPortalSeed("Gov.il", "gov.il", "Government & Official", "government israel official"),
            LocalPortalSeed("The Times of Israel", "timesofisrael.com", "News & Tech", "news israel tech economy")
        ),
        "UA" to listOf(
            LocalPortalSeed("Kmu.gov.ua", "kmu.gov.ua", "Government", "government ukraine official"),
            LocalPortalSeed("Kyiv Independent", "kyivindependent.com", "News", "news ukraine europe politics"),
            LocalPortalSeed("National Bank of Ukraine", "bank.gov.ua", "Finance & Banking", "finance economy banking ukraine")
        ),
        "RU" to listOf(
            LocalPortalSeed("Government of Russia", "government.ru", "Government", "government russia official"),
            LocalPortalSeed("Bank of Russia", "cbr.ru", "Finance & Banking", "finance central bank ruble economy russia"),
            LocalPortalSeed("TASS", "tass.com", "News", "news russia world economy science"),
            LocalPortalSeed("Moscow State University", "msu.ru", "Education & Students", "university student science education russia")
        ),
        "CO" to listOf(
            LocalPortalSeed("GOV.CO", "gov.co", "Government", "government colombia official services"),
            LocalPortalSeed("El Tiempo", "eltiempo.com", "News", "news colombia politics economy sports"),
            LocalPortalSeed("Banco de la República", "banrep.gov.co", "Finance & Banking", "finance economy central bank colombia"),
            LocalPortalSeed("Universidad Nacional de Colombia", "unal.edu.co", "Education & Students", "university student education research colombia")
        ),
        "CL" to listOf(
            LocalPortalSeed("Gob.cl", "gob.cl", "Government", "government chile official citizen services"),
            LocalPortalSeed("Emol Chile", "emol.com", "News", "news chile economy business sports"),
            LocalPortalSeed("Banco Central de Chile", "bcentral.cl", "Finance & Banking", "finance economy central bank chile"),
            LocalPortalSeed("Universidad de Chile", "uchile.cl", "Education & Students", "university student courses research chile")
        ),
        "PE" to listOf(
            LocalPortalSeed("Gob.pe", "gob.pe", "Government", "government peru official citizen services"),
            LocalPortalSeed("El Comercio Peru", "elcomercio.pe", "News", "news peru economy politics culture"),
            LocalPortalSeed("BCRP Central Bank Peru", "bcrp.gob.pe", "Finance & Banking", "finance economy central bank peru")
        ),
        "GR" to listOf(
            LocalPortalSeed("Gov.gr", "gov.gr", "Government", "government greece official services"),
            LocalPortalSeed("Ekathimerini", "ekathimerini.com", "News", "news greece economy europe culture"),
            LocalPortalSeed("Bank of Greece", "bankofgreece.gr", "Finance & Banking", "finance economy banking greece")
        ),
        "PT" to listOf(
            LocalPortalSeed("Gov.pt", "gov.pt", "Government", "government portugal official services"),
            LocalPortalSeed("Público Portugal", "publico.pt", "News", "news portugal culture science economy"),
            LocalPortalSeed("Banco de Portugal", "bportugal.pt", "Finance & Banking", "finance economy banking portugal"),
            LocalPortalSeed("University of Lisbon", "ulisboa.pt", "Education & Students", "university student research portugal")
        ),
        "BE" to listOf(
            LocalPortalSeed("Belgium.be", "belgium.be", "Government", "government belgium official services"),
            LocalPortalSeed("The Brussels Times", "brusselstimes.com", "News", "news belgium europe politics business"),
            LocalPortalSeed("National Bank of Belgium", "nbb.be", "Finance & Banking", "finance economy banking belgium"),
            LocalPortalSeed("KU Leuven", "kuleuven.be", "Education & Students", "university student research belgium")
        ),
        "AT" to listOf(
            LocalPortalSeed("Oesterreich.gv.at", "oesterreich.gv.at", "Government", "government austria official services"),
            LocalPortalSeed("ORF News Austria", "orf.at", "News", "news austria weather science culture"),
            LocalPortalSeed("University of Vienna", "univie.ac.at", "Education & Students", "university student research austria")
        ),
        "CZ" to listOf(
            LocalPortalSeed("Gov.cz", "gov.cz", "Government", "government czechia official services"),
            LocalPortalSeed("Radio Prague International", "english.radio.cz", "News", "news czechia culture business"),
            LocalPortalSeed("Czech National Bank", "cnb.cz", "Finance & Banking", "finance economy banking czechia"),
            LocalPortalSeed("Charles University", "cuni.cz", "Education & Students", "university student research prague czechia")
        ),
        "DK" to listOf(
            LocalPortalSeed("Life in Denmark", "lifeindenmark.borger.dk", "Government", "government denmark official citizen services"),
            LocalPortalSeed("DR News Denmark", "dr.dk", "News", "news denmark science culture"),
            LocalPortalSeed("Danmarks Nationalbank", "nationalbanken.dk", "Finance & Banking", "finance economy banking denmark"),
            LocalPortalSeed("University of Copenhagen", "ku.dk", "Education & Students", "university student research denmark")
        ),
        "FI" to listOf(
            LocalPortalSeed("Suomi.fi", "suomi.fi", "Government", "government finland official citizen services"),
            LocalPortalSeed("Yle News Finland", "yle.fi/news", "News", "news finland tech education society"),
            LocalPortalSeed("Bank of Finland", "suomenpankki.fi", "Finance & Banking", "finance economy banking finland"),
            LocalPortalSeed("University of Helsinki", "helsinki.fi", "Education & Students", "university student research finland")
        ),
        "RO" to listOf(
            LocalPortalSeed("Gov.ro", "gov.ro", "Government", "government romania official"),
            LocalPortalSeed("Romania Insider", "romania-insider.com", "News", "news romania business living"),
            LocalPortalSeed("National Bank of Romania", "bnr.ro", "Finance & Banking", "finance economy banking romania")
        ),
        "HU" to listOf(
            LocalPortalSeed("Kormany.hu", "kormany.hu", "Government", "government hungary official"),
            LocalPortalSeed("Daily News Hungary", "dailynewshungary.com", "News", "news hungary budapest economy"),
            LocalPortalSeed("Magyar Nemzeti Bank", "mnb.hu", "Finance & Banking", "finance economy banking hungary")
        ),
        "MA" to listOf(
            LocalPortalSeed("Maroc.ma", "maroc.ma", "Government", "government morocco official information"),
            LocalPortalSeed("Morocco World News", "moroccoworldnews.com", "News", "news morocco economy culture"),
            LocalPortalSeed("Bank Al-Maghrib", "bkam.ma", "Finance & Banking", "finance economy banking morocco")
        ),
        "GH" to listOf(
            LocalPortalSeed("Ghana.gov.gh", "ghana.gov.gh", "Government", "government ghana official services"),
            LocalPortalSeed("Graphic Online Ghana", "graphic.com.gh", "News", "news ghana business sports"),
            LocalPortalSeed("Bank of Ghana", "bog.gov.gh", "Finance & Banking", "finance economy banking ghana"),
            LocalPortalSeed("University of Ghana", "ug.edu.gh", "Education & Students", "university student admissions ghana")
        ),
        "ET" to listOf(
            LocalPortalSeed("Ethiopia.gov.et", "ethiopia.gov.et", "Government", "government ethiopia official"),
            LocalPortalSeed("Addis Standard", "addisstandard.com", "News", "news ethiopia politics economy"),
            LocalPortalSeed("National Bank of Ethiopia", "nbe.gov.et", "Finance & Banking", "finance economy banking ethiopia"),
            LocalPortalSeed("Addis Ababa University", "aau.edu.et", "Education & Students", "university student education ethiopia")
        ),
        "TZ" to listOf(
            LocalPortalSeed("Tanzania.go.tz", "tanzania.go.tz", "Government", "government tanzania official"),
            LocalPortalSeed("The Citizen Tanzania", "thecitizen.co.tz", "News", "news tanzania east africa business"),
            LocalPortalSeed("Bank of Tanzania", "bot.go.tz", "Finance & Banking", "finance economy banking tanzania")
        ),
        "QA" to listOf(
            LocalPortalSeed("Hukoomi Qatar", "hukoomi.gov.qa", "Government", "government qatar official services"),
            LocalPortalSeed("Al Jazeera", "aljazeera.com", "News", "news middle east world qatar"),
            LocalPortalSeed("Qatar Central Bank", "qcb.gov.qa", "Finance & Banking", "finance economy banking qatar"),
            LocalPortalSeed("Qatar University", "qu.edu.qa", "Education & Students", "university student courses qatar")
        ),
        "KW" to listOf(
            LocalPortalSeed("e.gov.kw Kuwait", "e.gov.kw", "Government", "government kuwait official services"),
            LocalPortalSeed("Kuwait Times", "kuwaittimes.com", "News", "news kuwait business gulf"),
            LocalPortalSeed("Central Bank of Kuwait", "cbk.gov.kw", "Finance & Banking", "finance economy banking kuwait")
        ),
        "OM" to listOf(
            LocalPortalSeed("Oman.om", "oman.om", "Government", "government oman official services"),
            LocalPortalSeed("Times of Oman", "timesofoman.com", "News", "news oman gulf business"),
            LocalPortalSeed("Central Bank of Oman", "cbo.gov.om", "Finance & Banking", "finance economy banking oman")
        ),
        "JO" to listOf(
            LocalPortalSeed("Jordan.gov.jo", "jordan.gov.jo", "Government", "government jordan official services"),
            LocalPortalSeed("The Jordan Times", "jordantimes.com", "News", "news jordan middle east economy"),
            LocalPortalSeed("Central Bank of Jordan", "cbj.gov.jo", "Finance & Banking", "finance economy banking jordan")
        ),
        "BT" to listOf(
            LocalPortalSeed("Royal Government of Bhutan", "gov.bt", "Government", "government bhutan official services"),
            LocalPortalSeed("Kuensel Bhutan", "kuenselonline.com", "News", "news bhutan national economy"),
            LocalPortalSeed("Royal Monetary Authority Bhutan", "rma.org.bt", "Finance & Banking", "finance economy banking bhutan"),
            LocalPortalSeed("Royal University of Bhutan", "rub.edu.bt", "Education & Students", "university student education bhutan")
        ),
        "MV" to listOf(
            LocalPortalSeed("Gov.mv Maldives", "gov.mv", "Government", "government maldives official services"),
            LocalPortalSeed("The Edition Maldives", "edition.mv", "News", "news maldives tourism business"),
            LocalPortalSeed("Maldives Monetary Authority", "mma.gov.mv", "Finance & Banking", "finance economy banking maldives")
        ),
        "KH" to listOf(
            LocalPortalSeed("Cambodia.gov.kh", "cambodia.gov.kh", "Government", "government cambodia official"),
            LocalPortalSeed("Khmer Times", "khmertimeskh.com", "News", "news cambodia business asean"),
            LocalPortalSeed("National Bank of Cambodia", "nbc.gov.kh", "Finance & Banking", "finance economy banking cambodia")
        ),
        "FJ" to listOf(
            LocalPortalSeed("Fiji Government", "fiji.gov.fj", "Government", "government fiji official services"),
            LocalPortalSeed("The Fiji Times", "fijitimes.com.fj", "News", "news fiji pacific business sports"),
            LocalPortalSeed("Reserve Bank of Fiji", "rbf.gov.fj", "Finance & Banking", "finance economy banking fiji"),
            LocalPortalSeed("University of the South Pacific", "usp.ac.fj", "Education & Students", "university student education fiji pacific")
        ),
        "IS" to listOf(
            LocalPortalSeed("Island.is Iceland", "island.is", "Government", "government iceland official services"),
            LocalPortalSeed("RÚV Iceland News", "ruv.is/english", "News", "news iceland nature science"),
            LocalPortalSeed("Central Bank of Iceland", "cb.is", "Finance & Banking", "finance economy banking iceland"),
            LocalPortalSeed("University of Iceland", "english.hi.is", "Education & Students", "university student research iceland")
        ),
        "EE" to listOf(
            LocalPortalSeed("Eesti.ee Estonia", "eesti.ee", "Government", "government estonia digital e-residency services"),
            LocalPortalSeed("ERR News Estonia", "news.err.ee", "News", "news estonia tech baltic economy"),
            LocalPortalSeed("University of Tartu", "ut.ee", "Education & Students", "university student science estonia")
        ),
        "KZ" to listOf(
            LocalPortalSeed("eGov.kz Kazakhstan", "egov.kz", "Government", "government kazakhstan official services"),
            LocalPortalSeed("The Astana Times", "astanatimes.com", "News", "news kazakhstan central asia economy"),
            LocalPortalSeed("National Bank of Kazakhstan", "nationalbank.kz", "Finance & Banking", "finance economy banking kazakhstan")
        ),
        "UZ" to listOf(
            LocalPortalSeed("Gov.uz Uzbekistan", "gov.uz", "Government", "government uzbekistan official services"),
            LocalPortalSeed("Kun.uz", "kun.uz/en", "News", "news uzbekistan economy business"),
            LocalPortalSeed("Central Bank of Uzbekistan", "cbu.uz", "Finance & Banking", "finance economy banking uzbekistan")
        ),
        "CR" to listOf(
            LocalPortalSeed("Presidencia Costa Rica", "presidencia.go.cr", "Government", "government costa rica official"),
            LocalPortalSeed("The Tico Times", "ticotimes.net", "News", "news costa rica nature travel business"),
            LocalPortalSeed("Banco Central de Costa Rica", "bccr.fi.cr", "Finance & Banking", "finance economy banking costa rica")
        ),
        "UY" to listOf(
            LocalPortalSeed("Gub.uy Uruguay", "gub.uy", "Government", "government uruguay official citizen services"),
            LocalPortalSeed("El País Uruguay", "elpais.com.uy", "News", "news uruguay economy sports"),
            LocalPortalSeed("Banco Central del Uruguay", "bcu.gub.uy", "Finance & Banking", "finance economy banking uruguay")
        )
    )

    // Compact table of all 195 UN-recognized countries:
    // Triple/Array format: iso|name|continent|ccTld|lang|ddgRegion
    private val RAW_195_COUNTRIES: List<String> = listOf(
        "AF|Afghanistan|Asia|.af|ps|wt-wt",
        "AL|Albania|Europe|.al|sq|wt-wt",
        "DZ|Algeria|Africa|.dz|ar|wt-wt",
        "AD|Andorra|Europe|.ad|ca|es-es",
        "AO|Angola|Africa|.ao|pt|wt-wt",
        "AG|Antigua and Barbuda|North America|.ag|en|wt-wt",
        "AR|Argentina|South America|.ar|es|ar-es",
        "AM|Armenia|Asia|.am|hy|wt-wt",
        "AU|Australia|Oceania|.au|en|au-en",
        "AT|Austria|Europe|.at|de|at-de",
        "AZ|Azerbaijan|Asia|.az|az|wt-wt",
        "BS|Bahamas|North America|.bs|en|wt-wt",
        "BH|Bahrain|Asia|.bh|ar|wt-wt",
        "BD|Bangladesh|Asia|.bd|bn|wt-wt",
        "BB|Barbados|North America|.bb|en|wt-wt",
        "BY|Belarus|Europe|.by|be|wt-wt",
        "BE|Belgium|Europe|.be|nl|be-nl",
        "BZ|Belize|North America|.bz|en|wt-wt",
        "BJ|Benin|Africa|.bj|fr|wt-wt",
        "BT|Bhutan|Asia|.bt|dz|wt-wt",
        "BO|Bolivia|South America|.bo|es|wt-wt",
        "BA|Bosnia and Herzegovina|Europe|.ba|bs|wt-wt",
        "BW|Botswana|Africa|.bw|en|wt-wt",
        "BR|Brazil|South America|.br|pt|br-pt",
        "BN|Brunei|Asia|.bn|ms|wt-wt",
        "BG|Bulgaria|Europe|.bg|bg|bg-bg",
        "BF|Burkina Faso|Africa|.bf|fr|wt-wt",
        "BI|Burundi|Africa|.bi|fr|wt-wt",
        "CV|Cabo Verde|Africa|.cv|pt|wt-wt",
        "KH|Cambodia|Asia|.kh|km|wt-wt",
        "CM|Cameroon|Africa|.cm|fr|wt-wt",
        "CA|Canada|North America|.ca|en|ca-en",
        "CF|Central African Republic|Africa|.cf|fr|wt-wt",
        "TD|Chad|Africa|.td|fr|wt-wt",
        "CL|Chile|South America|.cl|es|cl-es",
        "CN|China|Asia|.cn|zh|cn-zh",
        "CO|Colombia|South America|.co|es|co-es",
        "KM|Comoros|Africa|.km|ar|wt-wt",
        "CG|Congo (Republic)|Africa|.cg|fr|wt-wt",
        "CD|Congo (DR)|Africa|.cd|fr|wt-wt",
        "CR|Costa Rica|North America|.cr|es|wt-wt",
        "CI|Côte d'Ivoire|Africa|.ci|fr|wt-wt",
        "HR|Croatia|Europe|.hr|hr|hr-hr",
        "CU|Cuba|North America|.cu|es|wt-wt",
        "CY|Cyprus|Europe|.cy|el|wt-wt",
        "CZ|Czechia|Europe|.cz|cs|cz-cs",
        "DK|Denmark|Europe|.dk|da|dk-da",
        "DJ|Djibouti|Africa|.dj|fr|wt-wt",
        "DM|Dominica|North America|.dm|en|wt-wt",
        "DO|Dominican Republic|North America|.do|es|wt-wt",
        "EC|Ecuador|South America|.ec|es|wt-wt",
        "EG|Egypt|Africa|.eg|ar|wt-wt",
        "SV|El Salvador|North America|.sv|es|wt-wt",
        "GQ|Equatorial Guinea|Africa|.gq|es|wt-wt",
        "ER|Eritrea|Africa|.er|ti|wt-wt",
        "EE|Estonia|Europe|.ee|et|ee-et",
        "SZ|Eswatini|Africa|.sz|en|wt-wt",
        "ET|Ethiopia|Africa|.et|am|wt-wt",
        "FJ|Fiji|Oceania|.fj|en|wt-wt",
        "FI|Finland|Europe|.fi|fi|fi-fi",
        "FR|France|Europe|.fr|fr|fr-fr",
        "GA|Gabon|Africa|.ga|fr|wt-wt",
        "GM|Gambia|Africa|.gm|en|wt-wt",
        "GE|Georgia|Asia|.ge|ka|wt-wt",
        "DE|Germany|Europe|.de|de|de-de",
        "GH|Ghana|Africa|.gh|en|wt-wt",
        "GR|Greece|Europe|.gr|el|gr-el",
        "GD|Grenada|North America|.gd|en|wt-wt",
        "GT|Guatemala|North America|.gt|es|wt-wt",
        "GN|Guinea|Africa|.gn|fr|wt-wt",
        "GW|Guinea-Bissau|Africa|.gw|pt|wt-wt",
        "GY|Guyana|South America|.gy|en|wt-wt",
        "HT|Haiti|North America|.ht|fr|wt-wt",
        "HN|Honduras|North America|.hn|es|wt-wt",
        "HU|Hungary|Europe|.hu|hu|hu-hu",
        "IS|Iceland|Europe|.is|is|wt-wt",
        "IN|India|Asia|.in|en|in-en",
        "ID|Indonesia|Asia|.id|id|id-id",
        "IR|Iran|Asia|.ir|fa|wt-wt",
        "IQ|Iraq|Asia|.iq|ar|wt-wt",
        "IE|Ireland|Europe|.ie|en|ie-en",
        "IL|Israel|Asia|.il|he|il-he",
        "IT|Italy|Europe|.it|it|it-it",
        "JM|Jamaica|North America|.jm|en|wt-wt",
        "JP|Japan|Asia|.jp|ja|jp-jp",
        "JO|Jordan|Asia|.jo|ar|wt-wt",
        "KZ|Kazakhstan|Asia|.kz|kk|wt-wt",
        "KE|Kenya|Africa|.ke|en|wt-wt",
        "KI|Kiribati|Oceania|.ki|en|wt-wt",
        "KP|North Korea|Asia|.kp|ko|wt-wt",
        "KR|South Korea|Asia|.kr|ko|kr-kr",
        "KW|Kuwait|Asia|.kw|ar|wt-wt",
        "KG|Kyrgyzstan|Asia|.kg|ky|wt-wt",
        "LA|Laos|Asia|.la|lo|wt-wt",
        "LV|Latvia|Europe|.lv|lv|lv-lv",
        "LB|Lebanon|Asia|.lb|ar|wt-wt",
        "LS|Lesotho|Africa|.ls|en|wt-wt",
        "LR|Liberia|Africa|.lr|en|wt-wt",
        "LY|Libya|Africa|.ly|ar|wt-wt",
        "LI|Liechtenstein|Europe|.li|de|ch-de",
        "LT|Lithuania|Europe|.lt|lt|lt-lt",
        "LU|Luxembourg|Europe|.lu|fr|wt-wt",
        "MG|Madagascar|Africa|.mg|fr|wt-wt",
        "MW|Malawi|Africa|.mw|en|wt-wt",
        "MY|Malaysia|Asia|.my|ms|my-ms",
        "MV|Maldives|Asia|.mv|dv|wt-wt",
        "ML|Mali|Africa|.ml|fr|wt-wt",
        "MT|Malta|Europe|.mt|en|wt-wt",
        "MH|Marshall Islands|Oceania|.mh|en|wt-wt",
        "MR|Mauritania|Africa|.mr|ar|wt-wt",
        "MU|Mauritius|Africa|.mu|en|wt-wt",
        "MX|Mexico|North America|.mx|es|mx-es",
        "FM|Micronesia|Oceania|.fm|en|wt-wt",
        "MD|Moldova|Europe|.md|ro|wt-wt",
        "MC|Monaco|Europe|.mc|fr|fr-fr",
        "MN|Mongolia|Asia|.mn|mn|wt-wt",
        "ME|Montenegro|Europe|.me|sr|wt-wt",
        "MA|Morocco|Africa|.ma|ar|wt-wt",
        "MZ|Mozambique|Africa|.mz|pt|wt-wt",
        "MM|Myanmar|Asia|.mm|my|wt-wt",
        "NA|Namibia|Africa|.na|en|wt-wt",
        "NR|Nauru|Oceania|.nr|en|wt-wt",
        "NP|Nepal|Asia|.np|en|in-en",
        "NL|Netherlands|Europe|.nl|nl|nl-nl",
        "NZ|New Zealand|Oceania|.nz|en|nz-en",
        "NI|Nicaragua|North America|.ni|es|wt-wt",
        "NE|Niger|Africa|.ne|fr|wt-wt",
        "NG|Nigeria|Africa|.ng|en|wt-wt",
        "MK|North Macedonia|Europe|.mk|mk|wt-wt",
        "NO|Norway|Europe|.no|no|no-no",
        "OM|Oman|Asia|.om|ar|wt-wt",
        "PK|Pakistan|Asia|.pk|en|pk-en",
        "PW|Palau|Oceania|.pw|en|wt-wt",
        "PS|Palestine|Asia|.ps|ar|wt-wt",
        "PA|Panama|North America|.pa|es|wt-wt",
        "PG|Papua New Guinea|Oceania|.pg|en|wt-wt",
        "PY|Paraguay|South America|.py|es|wt-wt",
        "PE|Peru|South America|.pe|es|pe-es",
        "PH|Philippines|Asia|.ph|en|ph-en",
        "PL|Poland|Europe|.pl|pl|pl-pl",
        "PT|Portugal|Europe|.pt|pt|pt-pt",
        "QA|Qatar|Asia|.qa|ar|wt-wt",
        "RO|Romania|Europe|.ro|ro|ro-ro",
        "RU|Russia|Europe|.ru|ru|ru-ru",
        "RW|Rwanda|Africa|.rw|en|wt-wt",
        "KN|Saint Kitts and Nevis|North America|.kn|en|wt-wt",
        "LC|Saint Lucia|North America|.lc|en|wt-wt",
        "VC|Saint Vincent and the Grenadines|North America|.vc|en|wt-wt",
        "WS|Samoa|Oceania|.ws|en|wt-wt",
        "SM|San Marino|Europe|.sm|it|it-it",
        "ST|São Tomé and Príncipe|Africa|.st|pt|wt-wt",
        "SA|Saudi Arabia|Asia|.sa|ar|sa-ar",
        "SN|Senegal|Africa|.sn|fr|wt-wt",
        "RS|Serbia|Europe|.rs|sr|wt-wt",
        "SC|Seychelles|Africa|.sc|en|wt-wt",
        "SL|Sierra Leone|Africa|.sl|en|wt-wt",
        "SG|Singapore|Asia|.sg|en|sg-en",
        "SK|Slovakia|Europe|.sk|sk|sk-sk",
        "SI|Slovenia|Europe|.si|sl|sl-sl",
        "SB|Solomon Islands|Oceania|.sb|en|wt-wt",
        "SO|Somalia|Africa|.so|so|wt-wt",
        "ZA|South Africa|Africa|.za|en|za-en",
        "SS|South Sudan|Africa|.ss|en|wt-wt",
        "ES|Spain|Europe|.es|es|es-es",
        "LK|Sri Lanka|Asia|.lk|en|wt-wt",
        "SD|Sudan|Africa|.sd|ar|wt-wt",
        "SR|Suriname|South America|.sr|nl|wt-wt",
        "SE|Sweden|Europe|.se|sv|se-sv",
        "CH|Switzerland|Europe|.ch|de|ch-de",
        "SY|Syria|Asia|.sy|ar|wt-wt",
        "TJ|Tajikistan|Asia|.tj|tg|wt-wt",
        "TZ|Tanzania|Africa|.tz|sw|wt-wt",
        "TH|Thailand|Asia|.th|th|th-th",
        "TL|Timor-Leste|Asia|.tl|pt|wt-wt",
        "TG|Togo|Africa|.tg|fr|wt-wt",
        "TO|Tonga|Oceania|.to|en|wt-wt",
        "TT|Trinidad and Tobago|North America|.tt|en|wt-wt",
        "TN|Tunisia|Africa|.tn|ar|wt-wt",
        "TR|Turkey|Asia|.tr|tr|tr-tr",
        "TM|Turkmenistan|Asia|.tm|tk|wt-wt",
        "TV|Tuvalu|Oceania|.tv|en|wt-wt",
        "UG|Uganda|Africa|.ug|en|wt-wt",
        "UA|Ukraine|Europe|.ua|uk|ua-uk",
        "AE|United Arab Emirates|Asia|.ae|en|ae-en",
        "GB|United Kingdom|Europe|.uk|en|uk-en",
        "US|United States|North America|.us|en|us-en",
        "UY|Uruguay|South America|.uy|es|wt-wt",
        "UZ|Uzbekistan|Asia|.uz|uz|wt-wt",
        "VU|Vanuatu|Oceania|.vu|en|wt-wt",
        "VA|Vatican City|Europe|.va|it|it-it",
        "VE|Venezuela|South America|.ve|es|ve-es",
        "VN|Vietnam|Asia|.vn|vi|vn-vi",
        "YE|Yemen|Asia|.ye|ar|wt-wt",
        "ZM|Zambia|Africa|.zm|en|wt-wt",
        "ZW|Zimbabwe|Africa|.zw|en|wt-wt"
    )

    val ALL_COUNTRIES: List<WorldCountrySpec> by lazy {
        RAW_195_COUNTRIES.map { row ->
            val parts = row.split("|")
            val iso = parts[0]
            val name = parts[1]
            val continent = parts[2]
            val ccTld = parts[3]
            val lang = parts[4]
            val ddg = parts[5]
            val mapped = when {
                iso == "NP" -> SearchRegionFilter.NEPAL
                iso == "IN" -> SearchRegionFilter.INDIA
                iso == "US" -> SearchRegionFilter.USA
                iso == "GB" -> SearchRegionFilter.UK
                iso == "JP" -> SearchRegionFilter.JAPAN
                continent == "Europe" -> SearchRegionFilter.EUROPE
                else -> SearchRegionFilter.GLOBAL
            }
            val wikiSlug = name.replace(" ", "_")
            val curated = CURATED_LOCAL_PORTALS[iso].orEmpty()
            val universalFallbackPortals = buildList {
                addAll(curated)
                if (curated.none { it.categoryLabel.contains("Information", ignoreCase = true) }) {
                    add(
                        LocalPortalSeed(
                            brandName = "$name Official Information & Reference",
                            domain = "en.wikipedia.org",
                            categoryLabel = "Information & Reference",
                            categoryKeywords = "information history facts overview government economy education $name",
                            url = "https://en.wikipedia.org/wiki/$wikiSlug"
                        )
                    )
                }
                if (curated.none { it.categoryLabel.contains("Education", ignoreCase = true) }) {
                    add(
                        LocalPortalSeed(
                            brandName = "Education & Universities in $name",
                            domain = "en.wikipedia.org",
                            categoryLabel = "Education & Students",
                            categoryKeywords = "education universities colleges students schools scholarships $name",
                            url = "https://en.wikipedia.org/wiki/Education_in_$wikiSlug"
                        )
                    )
                }
                if (curated.none { it.categoryLabel.contains("Finance", ignoreCase = true) }) {
                    add(
                        LocalPortalSeed(
                            brandName = "Economy & Finance of $name",
                            domain = "data.worldbank.org",
                            categoryLabel = "Finance & Economy",
                            categoryKeywords = "finance economy gdp banking currency markets trade $name",
                            url = "https://data.worldbank.org/country/${iso.lowercase(Locale.US)}"
                        )
                    )
                }
                if (curated.none { it.categoryLabel.contains("Government", ignoreCase = true) }) {
                    add(
                        LocalPortalSeed(
                            brandName = "Government of $name",
                            domain = "en.wikipedia.org",
                            categoryLabel = "Government",
                            categoryKeywords = "government ministries official public services politics $name",
                            url = "https://en.wikipedia.org/wiki/Government_of_$wikiSlug"
                        )
                    )
                }
                if (curated.none { it.categoryLabel.contains("News", ignoreCase = true) }) {
                    add(
                        LocalPortalSeed(
                            brandName = "$name National News & Headlines",
                            domain = "news.google.com",
                            categoryLabel = "News",
                            categoryKeywords = "news breaking headlines today politics business sports $name",
                            url = "https://news.google.com/search?q=${name.replace(" ", "+")}&hl=${lang}-${iso}&gl=$iso"
                        )
                    )
                }
                if (curated.none { it.categoryLabel.contains("Health", ignoreCase = true) }) {
                    add(
                        LocalPortalSeed(
                            brandName = "WHO Health Profile — $name",
                            domain = "data.who.int",
                            categoryLabel = "Health & Medicine",
                            categoryKeywords = "health medicine hospital public health statistics disease $name",
                            url = "https://data.who.int/countries"
                        )
                    )
                }
                if (size < 6) {
                    add(
                        LocalPortalSeed(
                            brandName = "$name Travel, Culture & Guides",
                            domain = "en.wikivoyage.org",
                            categoryLabel = "Information & Travel",
                            categoryKeywords = "travel cities culture guide tourism map heritage $name",
                            url = "https://en.wikivoyage.org/wiki/$wikiSlug"
                        )
                    )
                }
            }
            WorldCountrySpec(
                isoCode = iso,
                name = name,
                flagEmoji = isoToFlagEmoji(iso),
                continent = continent,
                ccTld = ccTld,
                languageCode = lang,
                ddgRegionCode = ddg,
                googleNewsGl = iso,
                googleNewsHl = "${lang}-${iso}",
                mappedRegion = mapped,
                localPortals = universalFallbackPortals
            )
        }.sortedBy { it.name }
    }

    private val byIsoMap: Map<String, WorldCountrySpec> by lazy {
        buildMap {
            put("ALL", GLOBAL_COUNTRY)
            ALL_COUNTRIES.forEach { put(it.isoCode.uppercase(Locale.US), it) }
        }
    }

    fun findByCode(isoCode: String?): WorldCountrySpec? {
        if (isoCode.isNullOrBlank()) return GLOBAL_COUNTRY
        return byIsoMap[isoCode.trim().uppercase(Locale.US)]
    }

    fun findByLegacyRegion(region: SearchRegionFilter): WorldCountrySpec = when (region) {
        SearchRegionFilter.GLOBAL -> GLOBAL_COUNTRY
        SearchRegionFilter.NEPAL -> findByCode("NP") ?: GLOBAL_COUNTRY
        SearchRegionFilter.INDIA -> findByCode("IN") ?: GLOBAL_COUNTRY
        SearchRegionFilter.USA -> findByCode("US") ?: GLOBAL_COUNTRY
        SearchRegionFilter.UK -> findByCode("GB") ?: GLOBAL_COUNTRY
        SearchRegionFilter.JAPAN -> findByCode("JP") ?: GLOBAL_COUNTRY
        SearchRegionFilter.EUROPE -> findByCode("DE") ?: GLOBAL_COUNTRY
    }

    private val CAPITAL_AND_DEMONYM_TO_ISO: Map<String, String> = mapOf(
        "kathmandu" to "NP", "pokhara" to "NP", "nepali" to "NP", "nepalese" to "NP", "nepse" to "NP",
        "mumbai" to "IN", "delhi" to "IN", "bengaluru" to "IN", "bangalore" to "IN", "kolkata" to "IN", "chennai" to "IN", "indian" to "IN", "sensex" to "IN", "nifty" to "IN",
        "washington" to "US", "new york" to "US", "california" to "US", "american" to "US", "usa" to "US",
        "london" to "GB", "manchester" to "GB", "scotland" to "GB", "british" to "GB", "britain" to "GB", "england" to "GB",
        "tokyo" to "JP", "osaka" to "JP", "kyoto" to "JP", "japanese" to "JP",
        "berlin" to "DE", "munich" to "DE", "frankfurt" to "DE", "german" to "DE",
        "paris" to "FR", "lyon" to "FR", "french" to "FR",
        "toronto" to "CA", "vancouver" to "CA", "ottawa" to "CA", "montreal" to "CA", "canadian" to "CA",
        "sydney" to "AU", "melbourne" to "AU", "canberra" to "AU", "australian" to "AU",
        "dubai" to "AE", "abu dhabi" to "AE", "emirati" to "AE", "uae" to "AE",
        "seoul" to "KR", "busan" to "KR", "korean" to "KR",
        "beijing" to "CN", "shanghai" to "CN", "shenzhen" to "CN", "chinese" to "CN",
        "dhaka" to "BD", "bangladeshi" to "BD",
        "islamabad" to "PK", "karachi" to "PK", "lahore" to "PK", "pakistani" to "PK",
        "colombo" to "LK", "sri lankan" to "LK",
        "thimphu" to "BT", "bhutanese" to "BT",
        "singaporean" to "SG",
        "jakarta" to "ID", "bali" to "ID", "indonesian" to "ID",
        "manila" to "PH", "filipino" to "PH", "philippine" to "PH",
        "bangkok" to "TH", "thai" to "TH",
        "hanoi" to "VN", "saigon" to "VN", "vietnamese" to "VN",
        "kuala lumpur" to "MY", "malaysian" to "MY",
        "sao paulo" to "BR", "rio de janeiro" to "BR", "brazilian" to "BR",
        "mexico city" to "MX", "mexican" to "MX",
        "buenos aires" to "AR", "argentinian" to "AR",
        "madrid" to "ES", "barcelona" to "ES", "spanish" to "ES",
        "rome" to "IT", "milan" to "IT", "italian" to "IT",
        "amsterdam" to "NL", "dutch" to "NL", "holland" to "NL",
        "stockholm" to "SE", "swedish" to "SE",
        "oslo" to "NO", "norwegian" to "NO",
        "zurich" to "CH", "geneva" to "CH", "swiss" to "CH",
        "warsaw" to "PL", "polish" to "PL",
        "kyiv" to "UA", "ukrainian" to "UA",
        "istanbul" to "TR", "ankara" to "TR", "turkish" to "TR",
        "cairo" to "EG", "egyptian" to "EG",
        "lagos" to "NG", "abuja" to "NG", "nigerian" to "NG",
        "nairobi" to "KE", "kenyan" to "KE",
        "johannesburg" to "ZA", "cape town" to "ZA", "south african" to "ZA",
        "riyadh" to "SA", "jeddah" to "SA", "saudi" to "SA",
        "doha" to "QA", "qatari" to "QA",
        "auckland" to "NZ", "wellington" to "NZ", "kiwi" to "NZ",
        "dublin" to "IE", "irish" to "IE",
        "lisbon" to "PT", "portuguese" to "PT",
        "athens" to "GR", "greek" to "GR",
        "vienna" to "AT", "austrian" to "AT",
        "prague" to "CZ", "czech" to "CZ",
        "copenhagen" to "DK", "danish" to "DK",
        "helsinki" to "FI", "finnish" to "FI",
        "brussels" to "BE", "belgian" to "BE"
    )

    private val countriesSortedByNameLengthDesc: List<WorldCountrySpec> by lazy {
        ALL_COUNTRIES.sortedByDescending { it.name.length }
    }

    /**
     * Automatically detects whether a user's natural-language query mentions any of the 195
     * world countries, major capitals, or demonyms (e.g. "kathmandu weather", "nepal budget",
     * "brazil economy", "tokyo train pass").
     */
    fun detectCountryFromQuery(rawQuery: String): WorldCountrySpec? {
        val padded = " ${rawQuery.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()} "
        if (padded.length < 4) return null

        // 1. Check all 195 country names (longest first to avoid partial collisions like "Guinea" vs "Papua New Guinea")
        for (country in countriesSortedByNameLengthDesc) {
            val cleanName = country.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()
            if (cleanName.length >= 4 && padded.contains(" $cleanName ")) {
                return country
            }
        }
        // 2. Check capitals & demonyms
        for ((alias, iso) in CAPITAL_AND_DEMONYM_TO_ISO) {
            if (padded.contains(" $alias ")) {
                return findByCode(iso)
            }
        }
        return null
    }

    /**
     * Rotating 24/7 crawler seed generator spanning ALL 195 countries' Government, News, Finance,
     * Education/Student, and Information portals so every country's popular sites are continuously crawled.
     */
    fun getRotating195CountryCrawlerSeeds(cycleIndex: Int, batchSize: Int = 10): List<Pair<String, String>> {
        val pool = ALL_COUNTRIES.flatMap { c ->
            c.localPortals
                .filter { !it.domain.contains("news.google.com") }
                .map { portal -> portal.url to "${c.name} ${portal.categoryLabel}" }
        }
        if (pool.isEmpty()) return emptyList()
        val start = Math.floorMod(cycleIndex * batchSize, pool.size)
        return List(batchSize.coerceAtMost(pool.size)) { offset ->
            pool[(start + offset) % pool.size]
        }
    }

    /**
     * Builds country-scoped ccTLD live web discovery queries for ANY of the 195 countries
     * (covering Government, News, Finance, Education/Student, and Information sites dynamically).
     */
    fun buildCountryLiveCcTldQuery(country: WorldCountrySpec, coreQuery: String): String? {
        if (country.isGlobal) return null
        val tld = country.ccTld.trim().trimStart('.')
        if (tld.length < 2 || tld == "com") return "$coreQuery ${country.name}"
        return "$coreQuery site:.$tld"
    }

    /**
     * Searches all 195 countries + Global by name, ISO code, continent, or ccTLD in <1ms.
     */
    fun searchCountries(query: String): List<WorldCountrySpec> {
        val clean = query.trim().lowercase(Locale.US)
        if (clean.isEmpty()) {
            return listOf(GLOBAL_COUNTRY) + ALL_COUNTRIES
        }
        val matches = mutableListOf<Pair<Int, WorldCountrySpec>>()
        if ("global".contains(clean) || "world".contains(clean) || "all".contains(clean)) {
            matches.add(0 to GLOBAL_COUNTRY)
        }
        ALL_COUNTRIES.forEach { country ->
            val lowerName = country.name.lowercase(Locale.US)
            val lowerIso = country.isoCode.lowercase(Locale.US)
            val lowerCont = country.continent.lowercase(Locale.US)
            val lowerTld = country.ccTld.lowercase(Locale.US)
            val priority = when {
                lowerName == clean || lowerIso == clean -> 1
                lowerName.startsWith(clean) -> 2
                lowerName.contains(clean) -> 3
                lowerTld == clean || lowerTld == ".$clean" -> 4
                lowerCont.contains(clean) -> 5
                else -> -1
            }
            if (priority >= 0) {
                matches.add(priority to country)
            }
        }
        return matches.sortedWith(compareBy<Pair<Int, WorldCountrySpec>> { it.first }.thenBy { it.second.name })
            .map { it.second }
    }

    /**
     * Country Popular Site Resolver across Government, News, Finance, Student/Education,
     * Information, Science, Health, Shopping, and ccTLD-indexed Global Registry sites for all 195 countries.
     */
    fun findLocalizedCategoryResults(
        country: WorldCountrySpec,
        rawQuery: String,
        maxResults: Int = 8,
        categoryHint: String? = null
    ): List<WebsiteSearchResult> {
        if (country.isGlobal || rawQuery.isBlank()) return emptyList()
        val lowerQ = rawQuery.lowercase(Locale.US)
        val tokens = Bm25RankingEngine.tokenize(rawQuery, filterStopWords = true).filter { it.length >= 2 }
        val catTokens = categoryHint.orEmpty().lowercase(Locale.US).split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
        val results = mutableListOf<WebsiteSearchResult>()
        val seenUrls = HashSet<String>()
        val seenDomains = HashSet<String>()

        // 1. Score curated & universal country portals (Government, News, Finance, Education/Student, Health, Information)
        val scoredLocal = country.localPortals.map { portal ->
            val hay = "${portal.brandName} ${portal.categoryLabel} ${portal.categoryKeywords} ${country.name}".lowercase(Locale.US)
            val tokenHits = tokens.count { hay.contains(it) }
            val catHits = catTokens.count { hay.contains(it) }
            val explicitCountryHit = lowerQ.contains(country.name.lowercase(Locale.US))
            val relevance = (tokenHits * 6.5) + (catHits * 4.0) + if (explicitCountryHit) 3.5 else 0.0
            portal to relevance
        }.filter { it.second > 0.0 || lowerQ.contains(country.name.lowercase(Locale.US)) }
            .sortedByDescending { it.second }
            .take((maxResults + 1) / 2 + 2)

        scoredLocal.forEachIndexed { idx, (portal, relBonus) ->
            val cleanDom = PivaGlobalTopSitesRegistry.extractNormalizedHost(portal.domain)
            if (seenUrls.add(portal.url.lowercase(Locale.US))) {
                seenDomains.add(cleanDom)
                val bm25 = Bm25RankingEngine.scoreDocument(
                    rawQuery = rawQuery,
                    title = "${portal.brandName} — ${country.name} ${portal.categoryLabel}",
                    snippet = "Official ${country.name} ${portal.categoryLabel} website (${portal.domain}) covering ${portal.categoryKeywords}.",
                    urlOrDomain = portal.url,
                    keywords = portal.categoryKeywords,
                    baseDomainAuthority = 0.94,
                    nodeWeight = 1.24
                )
                results.add(
                    WebsiteSearchResult(
                        id = "local_${country.isoCode.lowercase(Locale.US)}_${portal.url.hashCode()}_$idx",
                        title = "${portal.brandName} — ${portal.categoryLabel} (${country.name})",
                        url = portal.url,
                        domain = cleanDom,
                        faviconUrl = "https://www.google.com/s2/favicons?sz=64&domain=$cleanDom",
                        snippet = "${country.flagEmoji} ${country.name} • ${portal.categoryLabel}: ${portal.brandName} (${cleanDom}) — ${portal.categoryKeywords.replaceFirstChar { it.uppercase(Locale.US) }}.",
                        sourceNode = "${country.flagEmoji} ${country.name} Local Index",
                        score = bm25.copy(totalScore = bm25.totalScore + relBonus + (maxResults - idx) * 0.5),
                        tags = listOf(country.name, portal.categoryLabel, country.ccTld),
                        publishedHint = country.name
                    )
                )
            }
        }

        // 2. Match high-traffic ccTLD & local sites from the 52,000+ PivaGlobalTopSitesRegistry
        val remainingAfterPortals = (maxResults - results.size).coerceAtLeast(0)
        if (remainingAfterPortals > 0) {
            val ccTldSites = runCatching {
                PivaGlobalTopSitesRegistry.searchByCountryCcTld(
                    country = country,
                    rawQuery = rawQuery,
                    categoryHint = categoryHint,
                    maxResults = remainingAfterPortals + 4
                )
            }.getOrDefault(emptyList())

            ccTldSites.forEachIndexed { idx, site ->
                if (results.size >= maxResults) return@forEachIndexed
                if (seenDomains.add(site.domain) && seenUrls.add(site.url.lowercase(Locale.US))) {
                    val baseRes = PivaGlobalTopSitesRegistry.toWebsiteSearchResult(site, rawQuery)
                    results.add(
                        baseRes.copy(
                            id = "local_cctld_${country.isoCode.lowercase(Locale.US)}_${site.domain.hashCode()}_$idx",
                            title = "${site.displayName} — ${site.category} (${country.name})",
                            snippet = "${country.flagEmoji} ${country.name} Local Site (#${site.globalRank} Global) • ${baseRes.snippet}",
                            sourceNode = "${country.flagEmoji} ${country.name} (${country.ccTld})",
                            tags = (listOf(country.name, country.ccTld) + baseRes.tags).distinct().take(4),
                            publishedHint = "${country.name} • #${site.globalRank}"
                        )
                    )
                }
            }
        }

        // 3. Fill any remaining slots from PivaMasterDirectoryEngine country matches
        val remaining = (maxResults - results.size).coerceAtLeast(0)
        if (remaining > 0) {
            val directorySites: List<MasterDirectorySite> = runCatching {
                PivaMasterDirectoryEngine.searchDirectory(
                    rawQuery = "$rawQuery ${country.name}",
                    regionFilter = country.mappedRegion,
                    maxResults = 20
                )
            }.getOrDefault(emptyList())

            directorySites
                .filter { site ->
                    val d = site.domain.lowercase(Locale.US)
                    d.endsWith(country.ccTld.lowercase(Locale.US)) ||
                        site.brandName.contains(country.name, ignoreCase = true) ||
                        site.categoryName.contains(country.name, ignoreCase = true)
                }
                .take(remaining)
                .forEachIndexed { idx, entry ->
                    val cleanDom = entry.domain.lowercase(Locale.US).removePrefix("www.")
                    val safeUrl = if (entry.url.startsWith("http")) entry.url else "https://$cleanDom"
                    if (seenDomains.add(cleanDom) && seenUrls.add(safeUrl.lowercase(Locale.US))) {
                        val bm25 = Bm25RankingEngine.scoreDocument(
                            rawQuery = rawQuery,
                            title = "${entry.brandName} — ${entry.categoryName}",
                            snippet = "${entry.brandName} (${country.name}) • ${entry.categoryName}.",
                            urlOrDomain = safeUrl,
                            baseDomainAuthority = 0.91,
                            nodeWeight = 1.18
                        )
                        results.add(
                            WebsiteSearchResult(
                                id = "local_dir_${country.isoCode.lowercase(Locale.US)}_${cleanDom.hashCode()}_$idx",
                                title = "${entry.brandName} — ${entry.categoryName}",
                                url = safeUrl,
                                domain = cleanDom,
                                faviconUrl = "https://www.google.com/s2/favicons?sz=64&domain=$cleanDom",
                                snippet = "${country.flagEmoji} ${country.name} • ${entry.categoryName} (${cleanDom}).",
                                sourceNode = "${country.flagEmoji} ${country.name}",
                                score = bm25,
                                tags = listOf(country.name, entry.categoryName)
                            )
                        )
                    }
                }
        }

        return results
    }

    /**
     * Checks whether a given domain matches the active country's ccTLD or curated portals,
     * providing a localized ranking boost when a specific country is selected.
     */
    fun computeLocalCountryBoost(country: WorldCountrySpec, domain: String, title: String = ""): Double {
        if (country.isGlobal) return 0.0
        val cleanDomain = domain.lowercase(Locale.US).removePrefix("www.")
        var boost = 0.0
        if (country.ccTld.length >= 3 && cleanDomain.endsWith(country.ccTld.lowercase(Locale.US))) {
            boost += 10.5
        }
        if (country.localPortals.any { cleanDomain == it.domain.lowercase(Locale.US) || cleanDomain.endsWith(".${it.domain.lowercase(Locale.US)}") }) {
            boost += 12.0
        }
        if (title.contains(country.name, ignoreCase = true)) {
            boost += 4.5
        }
        return boost
    }

    /**
     * Builds a country-aware Google News RSS search URL for ANY of the 195 world countries.
     */
    fun buildLocalizedGoogleNewsRssUrl(rawQuery: String, country: WorldCountrySpec): String {
        val encoded = PivaLiveWebSearchCrawler.urlEncodeUtf8(
            if (!country.isGlobal && !rawQuery.contains(country.name, ignoreCase = true)) {
                "$rawQuery ${country.name}"
            } else {
                rawQuery
            }
        )
        val gl = country.googleNewsGl.uppercase(Locale.US)
        val hl = country.googleNewsHl
        return "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=$gl&ceid=$gl:${country.languageCode}"
    }
}

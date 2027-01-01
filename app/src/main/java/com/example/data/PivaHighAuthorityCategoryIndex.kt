package com.example.data

import java.util.Locale

/**
 * Verified High-Domain-Authority (DA 90-100) Multi-Category Global Site Index & Extended Local
 * Country Multi-Category Catalog.
 *
 * Indexes curated, tracker-free high-authority sites across 16 universal categories with rich
 * structured metadata (description, authority score, category/subcategory, keywords, and country
 * affinity) so every user query — global or local-country — surfaces authoritative, detailed
 * results immediately and feeds the 24/7 autonomous crawler.
 */
object PivaHighAuthorityCategoryIndex {

    data class HighAuthoritySiteEntry(
        val domain: String,
        val displayName: String,
        val url: String,
        val category: String,
        val subCategory: String,
        val description: String,
        val authorityScore: Int,      // 85..100 verified Domain Authority score
        val keywords: String,
        val countryIso: String = "ALL"
    )

    val ALL_CATEGORIES: List<String> = listOf(
        "Encyclopedias & Reference",
        "Finance & Markets",
        "Health & Medicine",
        "Coding, AI & Engineering",
        "Science & Space",
        "World News & Journalism",
        "Education & Universities",
        "Government & Law",
        "Business & Startups",
        "Travel, Maps & Geography",
        "Weather & Climate",
        "Sports & Athletics",
        "Shopping & Tech Reviews",
        "Culture, Books & Media",
        "Cybersecurity & Privacy",
        "Food, Gardening & DIY"
    )

    val HIGH_DA_GLOBAL_SITES: List<HighAuthoritySiteEntry> = listOf(
        // 1. Encyclopedias & Reference
        HighAuthoritySiteEntry("en.wikipedia.org", "Wikipedia", "https://en.wikipedia.org/", "Encyclopedias & Reference", "Encyclopedia", "World's largest open encyclopedia covering science, history, geography, people, organizations, and general knowledge.", 100, "encyclopedia wiki facts history biography geography definition overview reference"),
        HighAuthoritySiteEntry("britannica.com", "Encyclopaedia Britannica", "https://www.britannica.com/", "Encyclopedias & Reference", "Encyclopedia", "Fact-checked scholarly encyclopedia providing authoritative articles on history, science, countries, and biographies.", 98, "encyclopedia britannica history biography science countries verified facts reference"),
        HighAuthoritySiteEntry("merriam-webster.com", "Merriam-Webster Dictionary", "https://www.merriam-webster.com/", "Encyclopedias & Reference", "Dictionary", "Authoritative English dictionary, thesaurus, etymology, pronunciation, and word usage reference.", 96, "dictionary definition meaning synonym thesaurus grammar vocabulary"),
        HighAuthoritySiteEntry("plato.stanford.edu", "Stanford Encyclopedia of Philosophy", "https://plato.stanford.edu/", "Encyclopedias & Reference", "Philosophy", "Peer-reviewed reference work on philosophy, logic, ethics, epistemology, and cognitive science.", 95, "philosophy ethics logic epistemology metaphysics stanford reference"),
        HighAuthoritySiteEntry("cia.gov", "CIA World Factbook", "https://www.cia.gov/the-world-factbook/", "Encyclopedias & Reference", "Country Profiles", "Comprehensive global reference profiles covering geography, demographics, economy, and government of every nation.", 96, "world factbook country statistics geography population economy government"),
        HighAuthoritySiteEntry("worldatlas.com", "WorldAtlas", "https://www.worldatlas.com/", "Encyclopedias & Reference", "Geography", "Detailed maps, country facts, flags, capitals, rivers, mountains, and world geography guides.", 92, "atlas maps countries capitals geography flags continents oceans"),
        HighAuthoritySiteEntry("ourworldindata.org", "Our World in Data", "https://ourworldindata.org/", "Encyclopedias & Reference", "Global Data", "Research and empirical statistics on global health, economy, energy, population, climate, and human progress.", 95, "statistics charts data poverty health energy climate economy global trends"),

        // 2. Finance & Markets
        HighAuthoritySiteEntry("investopedia.com", "Investopedia", "https://www.investopedia.com/", "Finance & Markets", "Investing Education", "Premier financial encyclopedia covering stocks, ETFs, crypto, personal finance, taxes, banking, and investing strategies.", 97, "finance investing stocks bonds etf crypto banking personal finance loan mortgage tax"),
        HighAuthoritySiteEntry("investing.com", "Investing.com", "https://www.investing.com/", "Finance & Markets", "Live Markets", "Real-time global stock quotes, forex exchange rates, commodities, indices, economic calendars, and market analysis.", 95, "stocks forex currency exchange gold oil crypto live quotes markets"),
        HighAuthoritySiteEntry("bloomberg.com", "Bloomberg", "https://www.bloomberg.com/", "Finance & Markets", "Financial News", "Global business, financial markets, central banks, macroeconomics, commodities, and corporate earnings coverage.", 97, "markets economy wall street central bank inflation earnings business finance"),
        HighAuthoritySiteEntry("finance.yahoo.com", "Yahoo Finance", "https://finance.yahoo.com/", "Finance & Markets", "Stock Quotes", "Live stock market quotes, company financials, earnings reports, portfolio tracking, and business news.", 96, "stock price ticker earnings market cap dividend portfolio finance"),
        HighAuthoritySiteEntry("ft.com", "Financial Times", "https://www.ft.com/", "Finance & Markets", "Global Economy", "Authoritative international economic journalism, global trade, capital markets, and banking analysis.", 96, "financial times global economy banking trade markets eurozone"),
        HighAuthoritySiteEntry("tradingview.com", "TradingView", "https://www.tradingview.com/", "Finance & Markets", "Charts & Technicals", "Interactive financial charting platform for stocks, crypto, forex, futures, and technical market indicators.", 94, "charts technical analysis stocks forex crypto candlestick trading"),
        HighAuthoritySiteEntry("morningstar.com", "Morningstar", "https://www.morningstar.com/", "Finance & Markets", "Funds & Research", "Independent mutual fund, ETF, and equity research ratings, valuation metrics, and retirement planning.", 93, "mutual funds etf ratings valuation portfolio retirement investing"),
        HighAuthoritySiteEntry("data.worldbank.org", "World Bank Open Data", "https://data.worldbank.org/", "Finance & Markets", "Macro Data", "Free open access to global GDP, inflation, trade, poverty, and development indicators for all countries.", 97, "gdp world bank macroeconomics development indicators country economy"),
        HighAuthoritySiteEntry("imf.org", "International Monetary Fund", "https://www.imf.org/", "Finance & Markets", "Global Finance", "World Economic Outlook reports, country economic assessments, monetary policy, and fiscal stability data.", 96, "imf monetary policy world economic outlook inflation debt gdp"),
        HighAuthoritySiteEntry("sec.gov", "U.S. SEC EDGAR", "https://www.sec.gov/edgar", "Finance & Markets", "Filings", "Official public company 10-K, 10-Q, S-1, and institutional investment filings database.", 97, "sec filings 10-k 10-q annual report corporate disclosures"),

        // 3. Health & Medicine
        HighAuthoritySiteEntry("mayoclinic.org", "Mayo Clinic", "https://www.mayoclinic.org/", "Health & Medicine", "Clinical Reference", "Trusted clinical information on diseases, symptoms, medical tests, medications, nutrition, and healthy living.", 97, "health medical symptoms disease treatment drugs diagnosis doctor nutrition"),
        HighAuthoritySiteEntry("who.int", "World Health Organization", "https://www.who.int/", "Health & Medicine", "Global Public Health", "Official global health guidance, disease outbreaks, vaccination standards, and international health statistics.", 98, "who public health vaccines global disease epidemiology guidelines"),
        HighAuthoritySiteEntry("my.clevelandclinic.org", "Cleveland Clinic", "https://my.clevelandclinic.org/", "Health & Medicine", "Clinical Guides", "Physician-reviewed health library explaining medical conditions, anatomy, procedures, and wellness.", 95, "cleveland clinic health library conditions symptoms treatment wellness"),
        HighAuthoritySiteEntry("medlineplus.gov", "NIH MedlinePlus", "https://medlineplus.gov/", "Health & Medicine", "NIH Health Info", "U.S. National Library of Medicine trusted resource on diseases, lab tests, drugs, supplements, and genetics.", 96, "nih medlineplus drugs supplements lab tests genetics health"),
        HighAuthoritySiteEntry("pubmed.ncbi.nlm.nih.gov", "PubMed (NCBI)", "https://pubmed.ncbi.nlm.nih.gov/", "Health & Medicine", "Biomedical Research", "Over 37 million peer-reviewed biomedical and life sciences journal citations and clinical studies.", 97, "pubmed clinical trial biomedical study medical journal research"),
        HighAuthoritySiteEntry("nhs.uk", "NHS Health A–Z", "https://www.nhs.uk/conditions/", "Health & Medicine", "Patient Care", "Clear, evidence-based medical guidance on symptoms, conditions, medicines, mental health, and first aid.", 96, "nhs health conditions medicines mental health first aid treatment"),
        HighAuthoritySiteEntry("cdc.gov", "CDC", "https://www.cdc.gov/", "Health & Medicine", "Disease Prevention", "Disease prevention, travel health advisories, immunization schedules, and public health data.", 97, "cdc vaccines infectious disease travel health prevention"),
        HighAuthoritySiteEntry("hopkinsmedicine.org", "Johns Hopkins Medicine", "https://www.hopkinsmedicine.org/", "Health & Medicine", "Medical Research", "Academic medical center health guides covering neurology, cardiology, oncology, and clinical care.", 95, "johns hopkins medicine cardiology neurology oncology health"),

        // 4. Coding, AI & Engineering
        HighAuthoritySiteEntry("developer.mozilla.org", "MDN Web Docs", "https://developer.mozilla.org/", "Coding, AI & Engineering", "Web Standards", "Definitive developer documentation for HTML, CSS, JavaScript, TypeScript, Web APIs, HTTP, and security.", 98, "mdn html css javascript typescript web api http frontend coding"),
        HighAuthoritySiteEntry("github.com", "GitHub", "https://github.com/", "Coding, AI & Engineering", "Open Source Code", "World's largest open-source code repository hosting libraries, frameworks, AI models, and software docs.", 99, "github open source repository git code library package framework"),
        HighAuthoritySiteEntry("stackoverflow.com", "Stack Overflow", "https://stackoverflow.com/", "Coding, AI & Engineering", "Developer Q&A", "Community-vetted programming answers, debugging solutions, algorithms, and architecture discussions.", 97, "programming error bug debug algorithm code solution developer"),
        HighAuthoritySiteEntry("docs.python.org", "Python Documentation", "https://docs.python.org/3/", "Coding, AI & Engineering", "Python", "Official Python 3 language reference, standard library documentation, and tutorials.", 96, "python programming tutorial standard library data science ai ml"),
        HighAuthoritySiteEntry("kotlinlang.org", "Kotlin Documentation", "https://kotlinlang.org/docs/home.html", "Coding, AI & Engineering", "Kotlin", "Official Kotlin language documentation covering coroutines, multiplatform, and Android development.", 95, "kotlin android coroutines compose jetbrains programming"),
        HighAuthoritySiteEntry("developer.android.com", "Android Developers", "https://developer.android.com/", "Coding, AI & Engineering", "Android SDK", "Official Jetpack Compose, Kotlin, Android SDK, Material 3, and Play architecture documentation.", 97, "android jetpack compose sdk gradle material3 mobile app development"),
        HighAuthoritySiteEntry("huggingface.co", "Hugging Face", "https://huggingface.co/", "Coding, AI & Engineering", "AI & NLP Models", "Open-source machine learning hub for LLMs, NLP transformers, datasets, embeddings, and multimodal models.", 95, "ai ml nlp transformers llm models datasets embeddings pytorch"),
        HighAuthoritySiteEntry("pytorch.org", "PyTorch", "https://pytorch.org/", "Coding, AI & Engineering", "Deep Learning", "Open-source machine learning framework for neural networks, GPU acceleration, and AI research.", 95, "pytorch deep learning neural network tensor machine learning ai"),
        HighAuthoritySiteEntry("scikit-learn.org", "scikit-learn", "https://scikit-learn.org/", "Coding, AI & Engineering", "Machine Learning", "Comprehensive Python machine learning library for classification, regression, clustering, and NLP pipelines.", 94, "machine learning ml regression classification clustering random forest nlp"),
        HighAuthoritySiteEntry("geeksforgeeks.org", "GeeksforGeeks", "https://www.geeksforgeeks.org/", "Coding, AI & Engineering", "CS & Algorithms", "Computer science tutorials covering data structures, algorithms, system design, and interview prep.", 94, "dsa algorithms data structures coding interview system design java c++ python"),

        // 5. Science & Space
        HighAuthoritySiteEntry("nasa.gov", "NASA", "https://www.nasa.gov/", "Science & Space", "Space Exploration", "Official space missions, James Webb Telescope imagery, Mars rovers, Earth climate science, and aeronautics.", 98, "nasa space mars moon telescope astronomy rockets earth science"),
        HighAuthoritySiteEntry("nature.com", "Nature", "https://www.nature.com/", "Science & Space", "Scientific Journal", "World-leading multidisciplinary peer-reviewed journal publishing breakthroughs across physics, biology, and AI.", 97, "nature science journal physics biology genetics climate research"),
        HighAuthoritySiteEntry("science.org", "Science (AAAS)", "https://www.science.org/", "Science & Space", "Scientific Journal", "Premier scientific research articles, policy analysis, and global science news from AAAS.", 96, "science aaas research discovery physics chemistry biology"),
        HighAuthoritySiteEntry("esa.int", "European Space Agency", "https://www.esa.int/", "Science & Space", "Space Agency", "European space exploration, Earth observation satellites, planetary missions, and astronomy.", 94, "esa space satellites astronomy euclid climate earth observation"),
        HighAuthoritySiteEntry("nationalgeographic.com", "National Geographic", "https://www.nationalgeographic.com/", "Science & Space", "Nature & History", "In-depth journalism and photography on wildlife, ecosystems, archaeology, history, and geography.", 96, "wildlife nature animals environment archaeology history geography"),
        HighAuthoritySiteEntry("quantamagazine.org", "Quanta Magazine", "https://www.quantamagazine.org/", "Science & Space", "Math & Physics", "Acclaimed science journalism explaining mathematics, theoretical physics, computer science, and biology.", 92, "mathematics quantum physics computer science biology discovery"),

        // 6. World News & Journalism
        HighAuthoritySiteEntry("reuters.com", "Reuters", "https://www.reuters.com/", "World News & Journalism", "Wire Service", "Fast, impartial global breaking news across world affairs, markets, business, technology, and climate.", 97, "breaking news world politics markets business technology latest"),
        HighAuthoritySiteEntry("apnews.com", "Associated Press", "https://apnews.com/", "World News & Journalism", "Wire Service", "Independent global news agency delivering verified breaking headlines, fact checks, and world coverage.", 97, "ap news breaking headlines world politics sports science fact check"),
        HighAuthoritySiteEntry("bbc.com", "BBC News", "https://www.bbc.com/news", "World News & Journalism", "Global Broadcast", "Trusted international news, world regions, technology, science, business, and live reporting.", 98, "bbc news world breaking uk asia europe africa americas live"),
        HighAuthoritySiteEntry("theguardian.com", "The Guardian", "https://www.theguardian.com/", "World News & Journalism", "International News", "Independent global news, investigative reporting, climate coverage, culture, and sport.", 96, "guardian news world climate politics culture tech opinion"),
        HighAuthoritySiteEntry("aljazeera.com", "Al Jazeera", "https://www.aljazeera.com/", "World News & Journalism", "Global News", "International breaking news and in-depth reporting across Middle East, Asia, Africa, Europe, and Americas.", 95, "al jazeera world news middle east asia africa global affairs"),
        HighAuthoritySiteEntry("npr.org", "NPR", "https://www.npr.org/", "World News & Journalism", "Public Radio & News", "In-depth news journalism, science reporting, culture, podcasts, and public radio broadcasts.", 96, "npr news podcasts culture science politics economy"),
        HighAuthoritySiteEntry("dw.com", "Deutsche Welle (DW)", "https://www.dw.com/", "World News & Journalism", "European News", "International news and analysis from Germany and Europe covering global politics, business, and science.", 94, "dw news europe germany world science business"),
        HighAuthoritySiteEntry("economist.com", "The Economist", "https://www.economist.com/", "World News & Journalism", "Global Analysis", "Weekly authoritative analysis on international geopolitics, macroeconomics, finance, and science.", 96, "economist geopolitics macroeconomics finance world analysis"),

        // 7. Education & Universities
        HighAuthoritySiteEntry("khanacademy.org", "Khan Academy", "https://www.khanacademy.org/", "Education & Universities", "Free Learning", "Free world-class lessons and interactive practice in math, science, economics, computing, and history.", 96, "free courses math physics chemistry biology economics coding study"),
        HighAuthoritySiteEntry("ocw.mit.edu", "MIT OpenCourseWare", "https://ocw.mit.edu/", "Education & Universities", "University Courses", "Free open publication of over 2,500 Massachusetts Institute of Technology university courses and lectures.", 96, "mit courses lectures computer science engineering math university"),
        HighAuthoritySiteEntry("coursera.org", "Coursera", "https://www.coursera.org/", "Education & Universities", "Online Degrees", "Online courses, professional certificates, and degrees from top global universities and tech leaders.", 95, "online courses certification university degree ai data science"),
        HighAuthoritySiteEntry("openstax.org", "OpenStax", "https://openstax.org/", "Education & Universities", "Free Textbooks", "Peer-reviewed, openly licensed college and high school textbooks in STEM, business, and humanities.", 93, "free textbooks college math physics biology chemistry economics"),
        HighAuthoritySiteEntry("archive.org", "Internet Archive", "https://archive.org/", "Education & Universities", "Digital Library", "Non-profit universal digital library of millions of free books, historical web pages, audio, and videos.", 97, "wayback machine free books digital library archive history audio"),
        HighAuthoritySiteEntry("scholar.google.com", "Google Scholar", "https://scholar.google.com/", "Education & Universities", "Academic Search", "Broad academic search across peer-reviewed papers, theses, books, citations, and court opinions.", 97, "academic papers citations journal thesis literature review scholar"),

        // 8. Government & Law
        HighAuthoritySiteEntry("un.org", "United Nations", "https://www.un.org/", "Government & Law", "International Org", "Official UN portal for international law, treaties, peace, sustainable development, and global agencies.", 98, "united nations un treaties international law global human rights sdg"),
        HighAuthoritySiteEntry("law.cornell.edu", "Cornell Legal Information Institute", "https://www.law.cornell.edu/", "Government & Law", "Law Reference", "Free public access to constitutions, statutes, Wex legal dictionary, and Supreme Court decisions.", 95, "law legal dictionary constitution statute supreme court rights"),
        HighAuthoritySiteEntry("europa.eu", "European Union Portal", "https://european-union.europa.eu/", "Government & Law", "Regional Gov", "Official EU legislation, member states, regulations (GDPR, AI Act), and citizen services.", 97, "european union eu law gdpr ai act policy treaties"),
        HighAuthoritySiteEntry("usa.gov", "USA.gov", "https://www.usa.gov/", "Government & Law", "National Gov", "Official portal for U.S. government benefits, taxes, passports, immigration, and federal agencies.", 97, "usa government passport visa tax benefits federal agencies", "US"),
        HighAuthoritySiteEntry("gov.uk", "GOV.UK", "https://www.gov.uk/", "Government & Law", "National Gov", "Official United Kingdom government portal for visas, taxes, driving, benefits, and public services.", 98, "uk government visa tax driving passport citizen services", "GB"),

        // 9. Business & Startups
        HighAuthoritySiteEntry("hbr.org", "Harvard Business Review", "https://hbr.org/", "Business & Startups", "Management", "Research-backed articles on leadership, corporate strategy, innovation, finance, and organizational management.", 96, "business strategy leadership management startup productivity hbr"),
        HighAuthoritySiteEntry("techcrunch.com", "TechCrunch", "https://techcrunch.com/", "Business & Startups", "Startups & VC", "Breaking technology news covering AI startups, venture capital funding, founders, and consumer tech.", 95, "startups venture capital tech news ai funding apps founders"),
        HighAuthoritySiteEntry("forbes.com", "Forbes", "https://www.forbes.com/", "Business & Startups", "Business & Wealth", "Global business journalism, entrepreneurship, leadership, rankings, and personal finance guides.", 96, "business entrepreneurs billionaires investing leadership rankings"),
        HighAuthoritySiteEntry("statista.com", "Statista", "https://www.statista.com/", "Business & Startups", "Market Statistics", "Market research statistics, industry reports, consumer insights, and global economic charts.", 95, "statistics market size industry data charts demographics"),

        // 10. Travel, Maps & Geography
        HighAuthoritySiteEntry("openstreetmap.org", "OpenStreetMap", "https://www.openstreetmap.org/", "Travel, Maps & Geography", "Open Maps", "Free editable global map with streets, transit, buildings, hiking trails, and points of interest.", 96, "maps directions streets places hiking openstreetmap coordinates"),
        HighAuthoritySiteEntry("en.wikivoyage.org", "Wikivoyage", "https://en.wikivoyage.org/", "Travel, Maps & Geography", "Travel Guides", "Free community-written worldwide travel guides for cities, countries, itineraries, safety, and transport.", 93, "travel guide city itinerary tourism destinations transport tips"),
        HighAuthoritySiteEntry("lonelyplanet.com", "Lonely Planet", "https://www.lonelyplanet.com/", "Travel, Maps & Geography", "Destination Guides", "Expert travel planning, destination guides, attractions, local culture, and budget travel tips.", 94, "travel destinations hotels attractions sightseeing vacation guides"),
        HighAuthoritySiteEntry("rome2rio.com", "Rome2Rio", "https://www.rome2rio.com/", "Travel, Maps & Geography", "Route Planning", "Global multi-modal transport planner showing flights, trains, buses, ferries, and driving routes.", 92, "flights trains buses routes travel distance how to get to"),

        // 11. Weather & Climate
        HighAuthoritySiteEntry("weather.gov", "NOAA National Weather Service", "https://www.weather.gov/", "Weather & Climate", "Forecasts & Radar", "Official weather forecasts, severe storm warnings, radar maps, and climate observations.", 96, "weather forecast radar storm hurricane temperature climate noaa"),
        HighAuthoritySiteEntry("windy.com", "Windy", "https://www.windy.com/", "Weather & Climate", "Interactive Weather", "Interactive real-time global wind, rain, temperature, air quality, and cyclone tracking maps.", 92, "live weather map wind rain cyclone forecast air quality"),
        HighAuthoritySiteEntry("ipcc.ch", "IPCC Climate Reports", "https://www.ipcc.ch/", "Weather & Climate", "Climate Science", "UN Intergovernmental Panel on Climate Change scientific assessment reports and climate projections.", 95, "climate change global warming emissions carbon ipcc report"),
        HighAuthoritySiteEntry("accuweather.com", "AccuWeather", "https://www.accuweather.com/", "Weather & Climate", "Local Forecasts", "Hourly, daily, and 15-day global local weather forecasts, UV index, and air quality alerts.", 94, "weather today tomorrow forecast rain temperature aqi"),

        // 12. Sports & Athletics
        HighAuthoritySiteEntry("espn.com", "ESPN", "https://www.espn.com/", "Sports & Athletics", "Global Sports", "Live sports scores, standings, stats, football, basketball, cricket, tennis, and breaking sports news.", 96, "sports scores football basketball soccer cricket tennis f1 nba"),
        HighAuthoritySiteEntry("espncricinfo.com", "ESPNcricinfo", "https://www.espncricinfo.com/", "Sports & Athletics", "Cricket", "Live cricket ball-by-ball commentary, international scorecards, IPL, World Cup, and player stats.", 94, "cricket live score ipl world cup test odi t20 match stats"),
        HighAuthoritySiteEntry("bbc.com/sport", "BBC Sport", "https://www.bbc.com/sport", "Sports & Athletics", "International Sport", "Premier League football, cricket, Formula 1, rugby, tennis, and Olympic live coverage.", 97, "football premier league champions league f1 tennis cricket olympics"),
        HighAuthoritySiteEntry("olympics.com", "Olympics.com", "https://olympics.com/", "Sports & Athletics", "Olympic Games", "Official Olympic Games schedules, medal tables, athlete profiles, and sports histories.", 95, "olympics medals athletes summer winter games athletics"),

        // 13. Shopping & Tech Reviews
        HighAuthoritySiteEntry("rtings.com", "RTINGS.com", "https://www.rtings.com/", "Shopping & Tech Reviews", "Lab Reviews", "Objective lab-tested reviews and comparisons for TVs, headphones, laptops, monitors, and appliances.", 93, "best review comparison laptop headphones tv monitor camera buy"),
        HighAuthoritySiteEntry("gsmarena.com", "GSMArena", "https://www.gsmarena.com/", "Shopping & Tech Reviews", "Smartphones", "Complete smartphone specifications, camera tests, battery benchmarks, and side-by-side phone comparisons.", 94, "smartphone specs phone review android iphone samsung camera battery"),
        HighAuthoritySiteEntry("amazon.com", "Amazon", "https://www.amazon.com/", "Shopping & Tech Reviews", "E-Commerce", "Global online marketplace for electronics, books, home essentials, fashion, and verified customer reviews.", 99, "buy shop price online store electronics books delivery"),

        // 14. Culture, Books & Media
        HighAuthoritySiteEntry("imdb.com", "IMDb", "https://www.imdb.com/", "Culture, Books & Media", "Movies & TV", "Authoritative database of movies, TV series, cast, ratings, box office, and episode guides.", 97, "movies tv shows cast ratings trailer box office film actor"),
        HighAuthoritySiteEntry("goodreads.com", "Goodreads", "https://www.goodreads.com/", "Culture, Books & Media", "Books & Reading", "Book recommendations, reader reviews, author bibliographies, and reading lists across every genre.", 95, "books novel author reading list book review fiction nonfiction"),
        HighAuthoritySiteEntry("gutenberg.org", "Project Gutenberg", "https://www.gutenberg.org/", "Culture, Books & Media", "Free E-Books", "Over 70,000 free public-domain classic books in EPUB, Kindle, and plain text formats.", 95, "free ebooks classic literature download pdf epub books"),
        HighAuthoritySiteEntry("ted.com", "TED Talks", "https://www.ted.com/", "Culture, Books & Media", "Talks & Ideas", "Curated talks and transcripts from leading thinkers across technology, science, design, and psychology.", 96, "ted talks speeches ideas science psychology innovation"),

        // 15. Cybersecurity & Privacy
        HighAuthoritySiteEntry("owasp.org", "OWASP Foundation", "https://owasp.org/", "Cybersecurity & Privacy", "App Security", "Global open-source application security standards including OWASP Top 10, cheat sheets, and testing guides.", 95, "cybersecurity owasp vulnerability xss sql injection appsec pentest"),
        HighAuthoritySiteEntry("cisa.gov", "CISA Security Advisories", "https://www.cisa.gov/", "Cybersecurity & Privacy", "Threat Alerts", "Official cybersecurity advisories, known exploited vulnerabilities catalog, and critical infrastructure guidance.", 96, "cve cybersecurity alert zero day ransomware vulnerability defense"),
        HighAuthoritySiteEntry("eff.org", "Electronic Frontier Foundation", "https://www.eff.org/", "Cybersecurity & Privacy", "Digital Privacy", "Digital rights, encryption guides, Surveillance Self-Defense, and open internet privacy advocacy.", 95, "privacy encryption digital rights surveillance security guide"),
        HighAuthoritySiteEntry("privacyguides.org", "Privacy Guides", "https://www.privacyguides.org/", "Cybersecurity & Privacy", "Privacy Tools", "Independent, open-source recommendations for secure browsers, VPNs, encrypted email, and password managers.", 90, "privacy tools vpn password manager encrypted email secure browser"),

        // 16. Food, Gardening & DIY
        HighAuthoritySiteEntry("seriouseats.com", "Serious Eats", "https://www.seriouseats.com/", "Food, Gardening & DIY", "Cooking Science", "Scientifically tested recipes, cooking techniques, ingredient guides, and kitchen equipment reviews.", 93, "recipes cooking food ingredients baking kitchen technique"),
        HighAuthoritySiteEntry("bbcgoodfood.com", "BBC Good Food", "https://www.bbcgoodfood.com/", "Food, Gardening & DIY", "Recipes", "Thousands of triple-tested everyday recipes, healthy meal plans, nutrition tips, and baking guides.", 94, "recipes meal prep healthy dinner dessert baking food"),
        HighAuthoritySiteEntry("rhs.org.uk", "Royal Horticultural Society", "https://www.rhs.org.uk/", "Food, Gardening & DIY", "Gardening", "Authoritative plant encyclopedia, vegetable growing calendars, pest guides, and garden design.", 93, "gardening plants flowers vegetables soil pruning horticulture"),
        HighAuthoritySiteEntry("ifixit.com", "iFixit Repair Guides", "https://www.ifixit.com/", "Food, Gardening & DIY", "DIY Repair", "Free step-by-step repair manuals for smartphones, laptops, electronics, cars, and home appliances.", 94, "diy repair fix phone laptop battery replacement manual guide")
    )

    private val byDomainMap: Map<String, HighAuthoritySiteEntry> by lazy {
        HIGH_DA_GLOBAL_SITES.associateBy { it.domain.lowercase(Locale.US).removePrefix("www.") }
    }

    private val byCategoryMap: Map<String, List<HighAuthoritySiteEntry>> by lazy {
        HIGH_DA_GLOBAL_SITES.groupBy { it.category }
    }

    fun lookupByDomain(domainOrUrl: String): HighAuthoritySiteEntry? {
        val clean = PivaGlobalTopSitesRegistry.extractNormalizedHost(domainOrUrl)
        if (clean.isBlank()) return null
        byDomainMap[clean]?.let { return it }
        val parts = clean.split('.')
        if (parts.size >= 3) {
            byDomainMap[parts.takeLast(2).joinToString(".")]?.let { return it }
        }
        return null
    }

    fun getSitesForCategory(category: String): List<HighAuthoritySiteEntry> =
        byCategoryMap[category].orEmpty()

    /**
     * Authority prior bonus (0.0 .. 0.14) for curated DA 90-100 global leaders.
     */
    fun computeAuthorityBonus(domainOrUrl: String): Double {
        val entry = lookupByDomain(domainOrUrl) ?: return 0.0
        return ((entry.authorityScore - 84).coerceIn(1, 16) / 16.0) * 0.14
    }

    /**
     * Finds the best matching verified High-DA sites for a user query + NLP/ML predicted categories.
     */
    fun findHighAuthorityMatches(
        rawQuery: String,
        predictedCategoryWeights: Map<String, Double> = emptyMap(),
        expandedTerms: List<String> = emptyList(),
        maxResults: Int = 6
    ): List<WebsiteSearchResult> {
        if (rawQuery.isBlank()) return emptyList()
        val queryTokens = (Bm25RankingEngine.tokenize(rawQuery, filterStopWords = true) + expandedTerms)
            .map { it.lowercase(Locale.US) }
            .filter { it.length >= 2 }
            .distinct()
        if (queryTokens.isEmpty() && predictedCategoryWeights.isEmpty()) return emptyList()

        val scored = HIGH_DA_GLOBAL_SITES.mapNotNull { entry ->
            val hay = "${entry.displayName} ${entry.domain} ${entry.category} ${entry.subCategory} ${entry.keywords} ${entry.description}".lowercase(Locale.US)
            val directMatches = queryTokens.count { tok -> hay.contains(tok) }
            val catProb = predictedCategoryWeights[entry.category] ?: 0.0
            val exactBrandHit = rawQuery.lowercase(Locale.US).contains(entry.displayName.lowercase(Locale.US)) ||
                rawQuery.lowercase(Locale.US).contains(entry.domain.substringBefore('.').lowercase(Locale.US))

            if (directMatches == 0 && catProb < 0.22 && !exactBrandHit) return@mapNotNull null

            val total = (directMatches * 4.5) +
                (catProb * 14.0) +
                (if (exactBrandHit) 18.0 else 0.0) +
                ((entry.authorityScore - 85).coerceAtLeast(0) * 0.35)
            entry to total
        }
            .sortedByDescending { it.second }
            .take(maxResults)

        return scored.mapIndexed { idx, (entry, bonus) ->
            val bm25 = Bm25RankingEngine.scoreDocument(
                rawQuery = rawQuery,
                title = "${entry.displayName} — ${entry.subCategory}",
                snippet = entry.description,
                urlOrDomain = entry.url,
                keywords = entry.keywords,
                baseDomainAuthority = (entry.authorityScore / 100.0).coerceIn(0.85, 1.0),
                nodeWeight = 1.32
            )
            WebsiteSearchResult(
                id = "high_da_${entry.domain.hashCode()}_$idx",
                title = "${entry.displayName} — ${entry.subCategory}",
                url = entry.url,
                domain = entry.domain,
                faviconUrl = "https://www.google.com/s2/favicons?sz=64&domain=${entry.domain}",
                snippet = "${entry.description} (Verified High-Authority • DA ${entry.authorityScore} • ${entry.category}).",
                sourceNode = "High-Authority ${entry.category}",
                tags = listOf(entry.category, "DA ${entry.authorityScore}", entry.subCategory),
                publishedHint = "DA ${entry.authorityScore}",
                score = bm25.copy(
                    trustScorePercent = entry.authorityScore,
                    totalScore = bm25.totalScore + (bonus * 0.25)
                )
            )
        }
    }

    private val OFFICIAL_GOVERNMENT_EXACT_DOMAINS: Set<String> = setOf(
        "usa.gov", "gov.uk", "canada.ca", "bund.de", "service-public.fr", "admin.ch",
        "government.nl", "government.se", "regjeringen.no", "governo.it", "belgium.be",
        "suomi.fi", "kormany.hu", "maroc.ma", "oman.om", "island.is", "eesti.ee",
        "gub.uy", "u.ae", "un.org", "europa.eu", "european-union.europa.eu", "who.int",
        "data.who.int", "nrb.org.np", "rbi.org.in", "bankofengland.co.uk", "bankofcanada.ca",
        "bundesbank.de", "banque-france.fr", "bok.or.kr", "sbp.org.pk", "bb.org.bd",
        "bnm.gov.my", "bcentral.cl", "banrep.gov.co", "bankofgreece.gr", "bportugal.pt",
        "nbb.be", "cnb.cz", "nationalbanken.dk", "suomenpankki.fi", "bnr.ro", "mnb.hu",
        "bkam.ma", "cb.is", "cbu.uz", "bccr.fi.cr", "nationalbank.kz", "imf.org",
        "worldbank.org", "data.worldbank.org", "unesco.org", "wto.org", "oecd.org",
        "sec.gov", "cdc.gov", "nih.gov", "medlineplus.gov", "nasa.gov", "cisa.gov",
        "weather.gov", "bls.gov", "federalreserve.gov", "nps.gov", "studentaid.gov", "cia.gov"
    )

    private val SOCIAL_MEDIA_HOSTS: Set<String> = setOf(
        "facebook.com", "m.facebook.com", "fb.com", "x.com", "twitter.com", "instagram.com",
        "youtube.com", "m.youtube.com", "youtu.be", "tiktok.com", "reddit.com", "old.reddit.com",
        "linkedin.com", "bsky.app", "threads.net", "mastodon.social", "pinterest.com",
        "tumblr.com", "quora.com", "discord.com", "t.me", "telegram.org", "snapchat.com",
        "twitch.tv", "news.ycombinator.com"
    )

    private val NEWS_OUTLET_HOSTS: Set<String> = setOf(
        "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "aljazeera.com", "cnn.com",
        "abcnews.go.com", "theguardian.com", "nytimes.com", "washingtonpost.com", "npr.org",
        "dw.com", "france24.com", "news.sky.com", "sky.com", "cbsnews.com", "nbcnews.com",
        "foxnews.com", "usatoday.com", "bloomberg.com", "ft.com", "cnbc.com", "wsj.com",
        "economist.com", "time.com", "newsweek.com", "politico.com", "euronews.com",
        "kathmandupost.com", "onlinekhabar.com", "ekantipur.com", "setopati.com", "ratopati.com",
        "thehindu.com", "indianexpress.com", "ndtv.com", "hindustantimes.com",
        "timesofindia.indiatimes.com", "aajtak.in", "livemint.com", "moneycontrol.com",
        "dawn.com", "geo.tv", "thedailystar.net", "prothomalo.com", "dailymirror.lk",
        "gulfnews.com", "khaleejtimes.com", "thenationalnews.com", "straitstimes.com",
        "channelnewsasia.com", "scmp.com", "japantimes.co.jp", "nhk.or.jp", "koreaherald.com",
        "spiegel.de", "lemonde.fr", "elpais.com", "corriere.it", "ansa.it", "nos.nl",
        "cbc.ca", "theglobeandmail.com", "abc.net.au", "smh.com.au", "news24.com",
        "dailymaverick.co.za", "punchng.com", "premiumtimesng.com", "nation.africa",
        "tass.com", "kyivindependent.com", "timesofisrael.com", "hurriyetdailynews.com",
        "arabnews.com", "thejakartapost.com", "kompas.com", "inquirer.net", "rappler.com",
        "thestar.com.my", "bangkokpost.com", "vnexpress.net", "rnz.co.nz", "news.google.com",
        "g1.globo.com", "folha.uol.com.br", "eluniversal.com.mx", "batimes.com.ar",
        "eltiempo.com", "emol.com", "elcomercio.pe", "ekathimerini.com", "publico.pt",
        "brusselstimes.com", "orf.at", "dr.dk", "yle.fi", "rte.ie", "irishtimes.com"
    )

    /**
     * Identifies official government, ministry, regulatory, central bank, and intergovernmental portals
     * so they are cleanly separated into the dedicated Government tab rather than mixed into Web.
     */
    fun isGovernmentSite(
        domain: String,
        url: String = "",
        sourceNode: String = "",
        tags: List<String> = emptyList()
    ): Boolean {
        val host = PivaGlobalTopSitesRegistry.extractNormalizedHost(domain.ifBlank { url })
        if (host.isBlank()) return false
        if (host in OFFICIAL_GOVERNMENT_EXACT_DOMAINS) return true
        if (OFFICIAL_GOVERNMENT_EXACT_DOMAINS.any { gov -> host.endsWith(".$gov") }) return true
        if (host.endsWith(".gov") || host.endsWith(".mil") ||
            host.contains(".gov.") || host.contains(".gob.") ||
            host.contains(".gouv.") || host.contains(".govt.") ||
            host.contains(".gv.at") || host.contains(".go.jp") ||
            host.contains(".go.ke") || host.contains(".go.id") ||
            host.contains(".go.th") || host.contains(".go.tz") ||
            host.contains(".go.cr") || host.endsWith(".nic.in")
        ) {
            return true
        }
        val tagOrNodeGov = sourceNode.contains("Government", ignoreCase = true) ||
            tags.any { it.equals("Government", ignoreCase = true) || it.equals("Government & Official", ignoreCase = true) || it.equals("Government & Law", ignoreCase = true) }
        return tagOrNodeGov && !host.endsWith("wikipedia.org") && !host.endsWith("britannica.com")
    }

    /**
     * Identifies social networks, social posts, and social profile pages so they appear cleanly
     * in the dedicated Social tab and NEVER pollute the Web tab.
     */
    fun isSocialMediaOrForumSite(
        domain: String,
        sourceNode: String = "",
        tags: List<String> = emptyList()
    ): Boolean {
        val host = PivaGlobalTopSitesRegistry.extractNormalizedHost(domain)
        if (host.isBlank()) return false
        if (SOCIAL_MEDIA_HOSTS.any { s -> host == s || host.endsWith(".$s") }) return true
        return sourceNode.contains("Social", ignoreCase = true) ||
            sourceNode.contains("Reddit Live", ignoreCase = true) ||
            sourceNode.contains("Bluesky", ignoreCase = true) ||
            sourceNode.contains("Mastodon", ignoreCase = true) ||
            sourceNode.contains("Lemmy", ignoreCase = true) ||
            tags.any {
                it.equals("Official Social", ignoreCase = true) ||
                    it.equals("Live Social Post", ignoreCase = true) ||
                    it.equals("Social Post", ignoreCase = true)
            }
    }

    /**
     * Identifies breaking-news articles & newspaper websites so they appear cleanly on the dedicated
     * News tab instead of crowding High-DA encyclopedias & reference sites on the Web tab.
     */
    fun isNewsPublisherOrBreakingPost(
        domain: String,
        url: String = "",
        sourceNode: String = "",
        tags: List<String> = emptyList()
    ): Boolean {
        val host = PivaGlobalTopSitesRegistry.extractNormalizedHost(domain.ifBlank { url })
        if (host.isBlank()) return false
        if (NEWS_OUTLET_HOSTS.any { n -> host == n || host.endsWith(".$n") }) return true
        return sourceNode.contains("Live News", ignoreCase = true) ||
            sourceNode.contains("Publisher RSS", ignoreCase = true) ||
            sourceNode.contains("Global Live Wire", ignoreCase = true) ||
            sourceNode.contains("Live RSS Post", ignoreCase = true) ||
            sourceNode.contains("Geo News", ignoreCase = true) ||
            tags.any { it.equals("News", ignoreCase = true) || it.equals("Breaking News", ignoreCase = true) }
    }

    /**
     * Builds the dedicated, query-relevant Government websites list for the Government tab by
     * combining live-crawled government pages, country-specific government portals, and high-DA
     * global public-sector institutions matching the user's query.
     */
    fun collectGovernmentSitesForQuery(
        rawQuery: String,
        allWebCandidates: List<WebsiteSearchResult>,
        activeCountry: PivaWorldCountriesEngine.WorldCountrySpec,
        maxResults: Int = 30
    ): List<WebsiteSearchResult> {
        val seenUrls = HashSet<String>()
        val seenDomains = HashSet<String>()
        val collected = ArrayList<WebsiteSearchResult>(maxResults)

        // 1. First preserve every real live-searched / crawled government page from the search pool
        allWebCandidates
            .filter { isGovernmentSite(it.domain, it.url, it.sourceNode, it.tags) }
            .forEach { site ->
                val urlKey = site.url.lowercase(Locale.US).trimEnd('/')
                if (seenUrls.add(urlKey)) {
                    seenDomains.add(PivaGlobalTopSitesRegistry.extractNormalizedHost(site.domain))
                    collected.add(
                        site.copy(
                            tags = (listOf("Official Government") + site.tags).distinct().take(4)
                        )
                    )
                }
            }

        // 2. Add matching country-specific official government & central bank portals
        val targetCountry = if (!activeCountry.isGlobal) {
            activeCountry
        } else {
            PivaWorldCountriesEngine.detectCountryFromQuery(rawQuery) ?: activeCountry
        }
        if (!targetCountry.isGlobal) {
            targetCountry.localPortals
                .filter { portal ->
                    isGovernmentSite(portal.domain, portal.url, portal.categoryLabel, listOf(portal.categoryLabel))
                }
                .forEachIndexed { idx, portal ->
                    val dom = PivaGlobalTopSitesRegistry.extractNormalizedHost(portal.domain)
                    val urlKey = portal.url.lowercase(Locale.US).trimEnd('/')
                    if (seenDomains.add(dom) && seenUrls.add(urlKey)) {
                        val cachedMeta = com.example.data.remote.PivaLiveWebSearchCrawler.getCachedHeadMetadata(portal.url)
                        val crawled = PivaContinuousCrawlerEngine.getCachedCrawledPage(portal.url)
                        val realDesc = cachedMeta?.metaDescription?.takeIf { it.length >= 24 }
                            ?: crawled?.metaDescription?.takeIf { it.length >= 24 }
                            ?: "Official ${targetCountry.name} ${portal.categoryLabel} portal ($dom)."
                        val bm25 = Bm25RankingEngine.scoreDocument(
                            rawQuery = rawQuery,
                            title = "${portal.brandName} — ${targetCountry.name} ${portal.categoryLabel}",
                            snippet = realDesc,
                            urlOrDomain = portal.url,
                            keywords = "${portal.categoryKeywords} ${targetCountry.name} government official",
                            baseDomainAuthority = 0.96,
                            nodeWeight = 1.30
                        )
                        collected.add(
                            WebsiteSearchResult(
                                id = "gov_country_${targetCountry.isoCode.lowercase(Locale.US)}_${dom.hashCode()}_$idx",
                                title = "${portal.brandName} (${targetCountry.name})",
                                url = portal.url,
                                domain = dom,
                                faviconUrl = "https://www.google.com/s2/favicons?sz=64&domain=$dom",
                                snippet = realDesc,
                                sourceNode = "${targetCountry.flagEmoji} ${targetCountry.name} Government",
                                tags = listOf("Official Government", targetCountry.name, portal.categoryLabel),
                                publishedHint = targetCountry.name,
                                score = bm25.copy(trustScorePercent = 96)
                            )
                        )
                    }
                }
        }

        // 3. Add matching global high-DA government & intergovernmental portals (UN, WHO, World Bank, IMF, SEC, NASA, EU, USA.gov, GOV.UK, CISA, NOAA)
        val queryTokens = Bm25RankingEngine.tokenize(rawQuery, filterStopWords = true)
            .map { it.lowercase(Locale.US) }
            .filter { it.length >= 2 }
        HIGH_DA_GLOBAL_SITES
            .filter { isGovernmentSite(it.domain, it.url, it.category, listOf(it.category)) }
            .mapNotNull { entry ->
                val hay = "${entry.displayName} ${entry.domain} ${entry.category} ${entry.subCategory} ${entry.keywords} ${entry.description}".lowercase(Locale.US)
                val hits = queryTokens.count { hay.contains(it) }
                val countryMatch = !targetCountry.isGlobal && entry.countryIso.equals(targetCountry.isoCode, ignoreCase = true)
                if (hits == 0 && !countryMatch && collected.size >= 4) return@mapNotNull null
                entry to (hits * 5.0 + if (countryMatch) 12.0 else 0.0 + (entry.authorityScore - 90) * 0.4)
            }
            .sortedByDescending { it.second }
            .forEachIndexed { idx, (entry, bonus) ->
                if (collected.size >= maxResults) return@forEachIndexed
                val dom = PivaGlobalTopSitesRegistry.extractNormalizedHost(entry.domain)
                val urlKey = entry.url.lowercase(Locale.US).trimEnd('/')
                if (seenDomains.add(dom) && seenUrls.add(urlKey)) {
                    val bm25 = Bm25RankingEngine.scoreDocument(
                        rawQuery = rawQuery,
                        title = "${entry.displayName} — ${entry.subCategory}",
                        snippet = entry.description,
                        urlOrDomain = entry.url,
                        keywords = entry.keywords,
                        baseDomainAuthority = entry.authorityScore / 100.0,
                        nodeWeight = 1.28
                    )
                    collected.add(
                        WebsiteSearchResult(
                            id = "gov_global_${dom.hashCode()}_$idx",
                            title = "${entry.displayName} — ${entry.subCategory}",
                            url = entry.url,
                            domain = dom,
                            faviconUrl = "https://www.google.com/s2/favicons?sz=64&domain=$dom",
                            snippet = entry.description,
                            sourceNode = "Verified Government & Public Sector",
                            tags = listOf("Official Government", entry.subCategory, "DA ${entry.authorityScore}"),
                            publishedHint = "DA ${entry.authorityScore}",
                            score = bm25.copy(
                                trustScorePercent = entry.authorityScore,
                                totalScore = bm25.totalScore + bonus * 0.25
                            )
                        )
                    )
                }
            }

        return collected
            .sortedByDescending { it.score.totalScore }
            .take(maxResults)
    }
}

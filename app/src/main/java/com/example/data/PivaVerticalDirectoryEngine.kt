package com.example.data

import com.example.data.remote.PivaLiveWebSearchCrawler
import java.util.Locale

data class VerticalTrafficSite(
    val name: String,
    val domain: String,
    val url: String,
    val summary: String,
    val trafficRankLabel: String,
    val trafficScore: Int, // 1..100 estimated live traffic & authority weight
    val regionTag: String = "Global"
)

/**
 * 50-Vertical Traffic-Ranked Website Directory & Live Crawl Engine.
 * Clicking any of the 50 topics immediately displays 20-30 top live-traffic websites
 * (Health: Mayo Clinic, Johns Hopkins...; Shopping: Amazon, eBay, Daraz, Shopify, Nykaa, Myntra...;
 * Coding: W3Schools, GeeksforGeeks, freeCodeCamp, TutorialsPoint...; Finance: CNBC, TradingView,
 * Mint, Moneycontrol...; News: BBC, CNN, Aaj Tak, Reuters...; Jobs/Social: LinkedIn...)
 * and supports functional live crawling to gather fresh page snippets & facts.
 */
object PivaVerticalDirectoryEngine {

    private fun s(
        name: String,
        domain: String,
        url: String,
        summary: String,
        rank: Int,
        score: Int,
        region: String = "Global"
    ) = VerticalTrafficSite(
        name = name,
        domain = domain,
        url = url,
        summary = summary,
        trafficRankLabel = "Top #$rank Traffic",
        trafficScore = score,
        regionTag = region
    )

    private val coreDirectories: Map<PivaVerticalId, List<VerticalTrafficSite>> = mapOf(
        PivaVerticalId.HEALTH to listOf(
            s("Mayo Clinic", "mayoclinic.org", "https://www.mayoclinic.org/diseases-conditions", "Clinical symptom checker, diseases, treatments, and peer-reviewed medical guides.", 1, 99),
            s("WebMD", "webmd.com", "https://www.webmd.com/", "Trusted consumer health news, symptom checker, drugs, and wellness reference.", 2, 97),
            s("Healthline", "healthline.com", "https://www.healthline.com/", "Evidence-based medical articles reviewed by clinicians and nutritionists.", 3, 96),
            s("NIH / MedlinePlus", "medlineplus.gov", "https://medlineplus.gov/", "U.S. National Library of Medicine health topics, lab tests, and drug info.", 4, 98),
            s("Cleveland Clinic", "my.clevelandclinic.org", "https://my.clevelandclinic.org/health", "Hospital-backed health library covering symptoms, diagnostics, and procedures.", 5, 97),
            s("Johns Hopkins Medicine", "hopkinsmedicine.org", "https://www.hopkinsmedicine.org/health", "Academic medical center guides on conditions, wellness, and clinical care.", 6, 98),
            s("World Health Organization (WHO)", "who.int", "https://www.who.int/health-topics", "Global public health data, disease outbreaks, vaccines, and guidelines.", 7, 98),
            s("NHS UK Health A–Z", "nhs.uk", "https://www.nhs.uk/conditions/", "Clear clinical guidance on conditions, medicines, and urgent care.", 8, 97),
            s("CDC Health Topics", "cdc.gov", "https://www.cdc.gov/health-topics.html", "Public health surveillance, immunization schedules, and prevention guides.", 9, 97),
            s("PubMed (NCBI)", "pubmed.ncbi.nlm.nih.gov", "https://pubmed.ncbi.nlm.nih.gov/", "37M+ peer-reviewed biomedical literature abstracts and clinical trials.", 10, 99),
            s("Medical News Today", "medicalnewstoday.com", "https://www.medicalnewstoday.com/", "Daily clinical research summaries and doctor-reviewed health explainers.", 11, 94),
            s("Drugs.com", "drugs.com", "https://www.drugs.com/", "Prescription drug interactions, pill identifier, dosage, and side effects.", 12, 95),
            s("Harvard Health Publishing", "health.harvard.edu", "https://www.health.harvard.edu/", "Harvard Medical School expert health reports and preventive medicine.", 13, 96),
            s("Verywell Health", "verywellhealth.com", "https://www.verywellhealth.com/", "Board-certified physician reviewed condition and treatment breakdowns.", 14, 93),
            s("Medscape", "medscape.com", "https://www.medscape.com/", "Clinical reference, medical news, and drug monographs for professionals.", 15, 94),
            s("Everyday Health", "everydayhealth.com", "https://www.everydayhealth.com/", "Condition management, diet plans, and daily wellness guides.", 16, 91),
            s("GoodRx Health", "goodrx.com", "https://www.goodrx.com/health-topic", "Medication affordability, clinical drug guides, and pharmacy comparisons.", 17, 92),
            s("Tata 1mg", "1mg.com", "https://www.1mg.com/", "Medicines database, lab diagnostics, and doctor-verified health articles.", 18, 92, "India / South Asia"),
            s("Practo Health", "practo.com", "https://www.practo.com/healthfeed", "Doctor consultations, clinic directory, and verified medical Q&A.", 19, 91, "India / South Asia"),
            s("Netmeds", "netmeds.com", "https://www.netmeds.com/health-library", "Pharmacy medicine reference and wellness library.", 20, 89, "India / South Asia"),
            s("RxList", "rxlist.com", "https://www.rxlist.com/", "Detailed pharmacology monographs, drug interactions, and medical dictionary.", 21, 91),
            s("Merck Manual", "merckmanuals.com", "https://www.merckmanuals.com/", "Comprehensive medical textbook for both patients and healthcare clinicians.", 22, 96),
            s("BMJ (British Medical Journal)", "bmj.com", "https://www.bmj.com/", "Global peer-reviewed clinical trials and medical practice updates.", 23, 95),
            s("The Lancet", "thelancet.com", "https://www.thelancet.com/", "Leading international medical journal publishing landmark health research.", 24, 96),
            s("KidsHealth", "kidshealth.org", "https://kidshealth.org/", "Pediatric medical advice for parents, children, and teens.", 25, 90)
        ),

        PivaVerticalId.ECOMMERCE to listOf(
            s("Amazon", "amazon.com", "https://www.amazon.com/", "Global marketplace for electronics, books, fashion, home essentials, and reviews.", 1, 99),
            s("eBay", "ebay.com", "https://www.ebay.com/", "Global auctions, refurbished tech, collectibles, and direct-buy listings.", 2, 97),
            s("Daraz", "daraz.com.np", "https://www.daraz.com.np/", "Leading South Asian e-commerce platform for electronics, fashion, and delivery.", 3, 96, "Nepal / South Asia"),
            s("Flipkart", "flipkart.com", "https://www.flipkart.com/", "Major Indian online store for smartphones, appliances, and fashion.", 4, 96, "India"),
            s("Shopify", "shopify.com", "https://www.shopify.com/", "Global e-commerce store builder and Shop marketplace for independent brands.", 5, 97),
            s("Nykaa", "nykaa.com", "https://www.nykaa.com/", "Top beauty, skincare, cosmetics, and wellness online shopping platform.", 6, 94, "India"),
            s("Myntra", "myntra.com", "https://www.myntra.com/", "Leading fashion, footwear, and lifestyle apparel marketplace.", 7, 94, "India"),
            s("Walmart", "walmart.com", "https://www.walmart.com/", "Everyday low prices on groceries, electronics, home goods, and appliances.", 8, 97),
            s("Alibaba", "alibaba.com", "https://www.alibaba.com/", "Global B2B wholesale marketplace connecting buyers directly with manufacturers.", 9, 96),
            s("AliExpress", "aliexpress.com", "https://www.aliexpress.com/", "Direct-to-consumer global marketplace for gadgets, accessories, and home items.", 10, 95),
            s("Etsy", "etsy.com", "https://www.etsy.com/", "Handmade crafts, vintage goods, custom gifts, and digital art.", 11, 94),
            s("Amazon India", "amazon.in", "https://www.amazon.in/", "Fast regional delivery for smartphones, laptops, home appliances, and books.", 12, 96, "India"),
            s("Target", "target.com", "https://www.target.com/", "Retail storefront for home decor, apparel, tech, and daily essentials.", 13, 95),
            s("Best Buy", "bestbuy.com", "https://www.bestbuy.com/", "Consumer electronics, laptops, TVs, cameras, and tech specifications.", 14, 95),
            s("Meesho", "meesho.com", "https://www.meesho.com/", "Value fashion, homeware, and regional direct-seller marketplace.", 15, 92, "India"),
            s("AJIO", "ajio.com", "https://www.ajio.com/", "Curated fashion, streetwear, and designer brand marketplace.", 16, 91, "India"),
            s("Hamrobazar", "hamrobazar.com", "https://hamrobazar.com/", "Nepal's largest online classifieds and local buying/selling marketplace.", 17, 92, "Nepal"),
            s("SastoDeal", "sastodeal.com", "https://www.sastodeal.com/", "Nepali online shopping destination for electronics, fashion, and lifestyle.", 18, 89, "Nepal"),
            s("Temu", "temu.com", "https://www.temu.com/", "Factory-direct online superstore for home, fashion, and accessories.", 19, 93),
            s("Newegg", "newegg.com", "https://www.newegg.com/", "PC hardware, GPUs, CPUs, gaming laptops, and component comparisons.", 20, 93),
            s("IKEA", "ikea.com", "https://www.ikea.com/", "Modern furniture, room inspiration, and modular home storage catalog.", 21, 95),
            s("Zara", "zara.com", "https://www.zara.com/", "Contemporary apparel, seasonal collections, and fashion lookbooks.", 22, 92),
            s("Costco", "costco.com", "https://www.costco.com/", "Bulk warehouse pricing on electronics, groceries, and appliances.", 23, 93),
            s("Decathlon", "decathlon.com", "https://www.decathlon.com/", "Sporting goods, outdoor trekking gear, cycling, and fitness equipment.", 24, 92),
            s("GSMArena", "gsmarena.com", "https://www.gsmarena.com/", "Detailed smartphone specs, benchmarks, camera tests, and side-by-side compare.", 25, 94)
        ),

        PivaVerticalId.CODING to listOf(
            s("W3Schools", "w3schools.com", "https://www.w3schools.com/", "Interactive HTML, CSS, JavaScript, Python, SQL, and Java tutorials with Try-It editor.", 1, 98),
            s("GeeksforGeeks", "geeksforgeeks.org", "https://www.geeksforgeeks.org/", "Data structures, algorithms, interview prep, system design, and CS tutorials.", 2, 98),
            s("freeCodeCamp", "freecodecamp.org", "https://www.freecodecamp.org/learn", "Free full-stack web dev, Python, data science, and hands-on coding certifications.", 3, 98),
            s("TutorialsPoint", "tutorialspoint.com", "https://www.tutorialspoint.com/", "Comprehensive developer manuals, online compilers, and language references.", 4, 96),
            s("Stack Overflow", "stackoverflow.com", "https://stackoverflow.com/", "World's largest developer Q&A knowledge base for debugging and architecture.", 5, 99),
            s("GitHub", "github.com", "https://github.com/explore", "Open-source repositories, trending frameworks, code search, and documentation.", 6, 99),
            s("MDN Web Docs", "developer.mozilla.org", "https://developer.mozilla.org/", "Gold-standard reference for Web APIs, HTML, CSS, JavaScript, and HTTP.", 7, 99),
            s("LeetCode", "leetcode.com", "https://leetcode.com/problemset/", "Algorithmic problem solving, coding contests, and technical interview prep.", 8, 96),
            s("Android Developers", "developer.android.com", "https://developer.android.com/", "Official Kotlin, Jetpack Compose, Material 3, and Android SDK documentation.", 9, 98),
            s("Kotlin Docs", "kotlinlang.org", "https://kotlinlang.org/docs/home.html", "Official Kotlin language specification, coroutines, and multiplatform guides.", 10, 97),
            s("Python Docs", "docs.python.org", "https://docs.python.org/3/", "Official Python 3 standard library reference and language tutorial.", 11, 98),
            s("HackerRank", "hackerrank.com", "https://www.hackerrank.com/", "Coding challenges, SQL/Python tracks, and skill certification.", 12, 94),
            s("Programiz", "programiz.com", "https://www.programiz.com/", "Beginner-friendly tutorials and online compilers for C, C++, Java, and Python.", 13, 94),
            s("DEV Community", "dev.to", "https://dev.to/", "Practical software engineering articles, tutorials, and open developer discussions.", 14, 93),
            s("DigitalOcean Community", "digitalocean.com", "https://www.digitalocean.com/community/tutorials", "Step-by-step Linux, Docker, Nginx, and cloud server engineering tutorials.", 15, 95),
            s("Real Python", "realpython.com", "https://realpython.com/", "In-depth Python engineering articles, async patterns, and best practices.", 16, 94),
            s("Baeldung", "baeldung.com", "https://www.baeldung.com/", "Deep Java, Spring Boot, and Kotlin backend engineering guides.", 17, 94),
            s("JavaTpoint", "javatpoint.com", "https://www.javatpoint.com/", "Structured tutorials across Java, DBMS, OS, Networking, and Web dev.", 18, 92),
            s("React Docs", "react.dev", "https://react.dev/learn", "Official React interactive documentation, hooks, and UI architecture.", 19, 96),
            s("Rust Documentation", "doc.rust-lang.org", "https://doc.rust-lang.org/book/", "The Rust Programming Language book, Cargo docs, and systems guides.", 20, 96),
            s("Codecademy", "codecademy.com", "https://www.codecademy.com/", "Interactive guided coding paths for web, mobile, and data engineering.", 21, 93),
            s("CSS-Tricks", "css-tricks.com", "https://css-tricks.com/", "Modern Flexbox, Grid, responsive design, and front-end engineering Almanac.", 22, 93),
            s("LinkedIn Engineering", "linkedin.com", "https://www.linkedin.com/pulse/topics/technology-s5/", "Verified software engineering posts, career insights, and architecture articles.", 23, 95),
            s("Kaggle", "kaggle.com", "https://www.kaggle.com/", "Machine learning notebooks, open datasets, and Python data science competitions.", 24, 96),
            s("Roadmap.sh", "roadmap.sh", "https://roadmap.sh/", "Community-curated step-by-step developer roadmaps for every tech stack.", 25, 95)
        ),

        PivaVerticalId.FINANCE to listOf(
            s("CNBC", "cnbc.com", "https://www.cnbc.com/markets/", "Real-time stock markets, macroeconomics, earnings, and global financial news.", 1, 98),
            s("TradingView", "tradingview.com", "https://www.tradingview.com/markets/", "Live interactive stock, forex, and crypto charts with technical analysis.", 2, 98),
            s("Moneycontrol", "moneycontrol.com", "https://www.moneycontrol.com/", "Live Sensex/Nifty market quotes, mutual funds, IPOs, and business news.", 3, 97, "India"),
            s("Mint (Livemint)", "livemint.com", "https://www.livemint.com/market", "In-depth business, personal finance, markets, and economic policy reporting.", 4, 96, "India"),
            s("Yahoo Finance", "finance.yahoo.com", "https://finance.yahoo.com/", "Live stock quotes, financial statements, ETFs, and portfolio market data.", 5, 98),
            s("Bloomberg", "bloomberg.com", "https://www.bloomberg.com/markets", "Global markets, commodities, central banks, and institutional finance.", 6, 98),
            s("Investing.com", "investing.com", "https://www.investing.com/", "Global live indices, economic calendar, forex rates, and futures data.", 7, 97),
            s("Reuters Markets", "reuters.com", "https://www.reuters.com/markets/", "Fast, unbiased global financial, corporate, and macroeconomic dispatches.", 8, 98),
            s("MarketWatch", "marketwatch.com", "https://www.marketwatch.com/", "Stock market news, retirement planning, and real-time market movers.", 9, 95),
            s("Investopedia", "investopedia.com", "https://www.investopedia.com/", "Clear definitions and tutorials on investing, valuation, ratios, and taxes.", 10, 97),
            s("The Economic Times", "economictimes.indiatimes.com", "https://economictimes.indiatimes.com/markets", "South Asian markets, corporate earnings, startups, and wealth management.", 11, 96, "India"),
            s("Financial Times", "ft.com", "https://www.ft.com/markets", "Global capital markets, sovereign debt, and macroeconomic analysis.", 12, 96),
            s("Wall Street Journal", "wsj.com", "https://www.wsj.com/finance", "Financial journalism covering Wall Street, banking, and global commerce.", 13, 96),
            s("Morningstar", "morningstar.com", "https://www.morningstar.com/", "Independent ETF, mutual fund, and equity fundamental research ratings.", 14, 95),
            s("Seeking Alpha", "seekingalpha.com", "https://seekingalpha.com/", "Earnings call transcripts, dividend metrics, and crowd-sourced equity research.", 15, 93),
            s("Screener.in", "screener.in", "https://www.screener.in/", "Fundamental financial screening, balance sheets, and ratios for listed companies.", 16, 94, "India"),
            s("Zerodha Varsity", "zerodha.com", "https://zerodha.com/varsity/", "Free structured modules on stock markets, options, fundamental & technical analysis.", 17, 95, "India"),
            s("NerdWallet", "nerdwallet.com", "https://www.nerdwallet.com/", "Personal finance calculators, banking, credit cards, and budgeting guides.", 18, 94),
            s("ShareSansar", "sharesansar.com", "https://www.sharesansar.com/", "Live NEPSE market updates, IPO announcements, and Nepali financial news.", 19, 93, "Nepal"),
            s("MeroLagani", "merolagani.com", "https://merolagani.com/", "Nepal Stock Exchange (NEPSE) floorsheet, company reports, and market analytics.", 20, 93, "Nepal"),
            s("CoinMarketCap", "coinmarketcap.com", "https://coinmarketcap.com/", "Live cryptocurrency market capitalization, volume, and token prices.", 21, 95),
            s("Forbes Advisor", "forbes.com", "https://www.forbes.com/advisor/", "Personal finance comparisons, mortgages, taxes, and investing guides.", 22, 94),
            s("World Bank Data", "data.worldbank.org", "https://data.worldbank.org/", "Authoritative GDP, inflation, trade, and global macroeconomic datasets.", 23, 97),
            s("IMF Data", "imf.org", "https://www.imf.org/en/Data", "World Economic Outlook reports and international monetary statistics.", 24, 96),
            s("LinkedIn Finance News", "linkedin.com", "https://www.linkedin.com/pulse/topics/finance-s6/", "Executive market commentary and verified financial leadership insights.", 25, 94)
        ),

        PivaVerticalId.NEWS to listOf(
            s("BBC News", "bbc.com", "https://www.bbc.com/news", "Trusted international breaking news, world affairs, science, and live reports.", 1, 99),
            s("Reuters", "reuters.com", "https://www.reuters.com/", "Fast wire-service global news covering world events, business, and tech.", 2, 99),
            s("CNN", "cnn.com", "https://www.cnn.com/", "Live global breaking news, US & international politics, and special reports.", 3, 97),
            s("Associated Press (AP)", "apnews.com", "https://apnews.com/", "Independent fact-checked wire journalism from bureaus worldwide.", 4, 99),
            s("The Guardian", "theguardian.com", "https://www.theguardian.com/international", "Open-access international news, investigative journalism, and culture.", 5, 97),
            s("Al Jazeera", "aljazeera.com", "https://www.aljazeera.com/", "24/7 international news coverage across Asia, Middle East, Africa, and Europe.", 6, 96),
            s("ABC News", "abcnews.go.com", "https://abcnews.go.com/", "Breaking US and global headlines, live updates, and investigative news.", 7, 96),
            s("Sky News", "news.sky.com", "https://news.sky.com/", "Live UK and international breaking news, analysis, and politics.", 8, 96),
            s("CNBC News", "cnbc.com", "https://www.cnbc.com/", "Global business, economy, technology, and market-moving headlines.", 9, 97),
            s("Aaj Tak", "aajtak.in", "https://www.aajtak.in/", "Fast live Indian breaking news, national affairs, sports, and election coverage.", 10, 95, "India"),
            s("NDTV", "ndtv.com", "https://www.ndtv.com/", "India and world news, tech, cricket, and live broadcast reports.", 11, 95, "India"),
            s("The Hindu", "thehindu.com", "https://www.thehindu.com/", "Authoritative Indian national journalism, editorials, and policy reporting.", 12, 96, "India"),
            s("Times of India", "timesofindia.indiatimes.com", "https://timesofindia.indiatimes.com/", "High-traffic daily news covering India, global headlines, and entertainment.", 13, 95, "India"),
            s("The Indian Express", "indianexpress.com", "https://indianexpress.com/", "Deep explainers, national reporting, and investigative journalism.", 14, 95, "India"),
            s("The Kathmandu Post", "kathmandupost.com", "https://kathmandupost.com/", "Nepal's premier English daily covering politics, economy, and society.", 15, 95, "Nepal"),
            s("Onlinekhabar English", "english.onlinekhabar.com", "https://english.onlinekhabar.com/", "Fast breaking news, culture, and current events from Nepal.", 16, 94, "Nepal"),
            s("The Himalayan Times", "thehimalayantimes.com", "https://thehimalayantimes.com/", "Daily reporting from Kathmandu across business, sports, and world affairs.", 17, 93, "Nepal"),
            s("NPR News", "npr.org", "https://www.npr.org/sections/news/", "Public radio journalism, audio briefings, and science/culture coverage.", 18, 97),
            s("Deutsche Welle (DW)", "dw.com", "https://www.dw.com/en/top-stories/s-9097", "European and global news, documentaries, and analytical reporting.", 19, 96),
            s("France 24", "france24.com", "https://www.france24.com/en/", "International news from Paris covering Europe, Africa, and global diplomacy.", 20, 95),
            s("New York Times", "nytimes.com", "https://www.nytimes.com/", "Global reporting, investigations, technology, and world analysis.", 21, 97),
            s("Washington Post", "washingtonpost.com", "https://www.washingtonpost.com/", "National policy, international reporting, and investigative journalism.", 22, 96),
            s("Mint News", "livemint.com", "https://www.livemint.com/", "Business, economy, startups, and technology headlines.", 23, 95, "India"),
            s("Moneycontrol News", "moneycontrol.com", "https://www.moneycontrol.com/news/", "Fast market, business, and economic news updates.", 24, 95, "India"),
            s("LinkedIn News", "linkedin.com", "https://www.linkedin.com/news/", "Curated industry headlines and professional perspectives from leaders.", 25, 95)
        ),

        PivaVerticalId.EDUCATION to listOf(
            s("Wikipedia", "en.wikipedia.org", "https://en.wikipedia.org/wiki/Main_Page", "Free multilingual encyclopedia covering 6.9M+ topics with citations.", 1, 99),
            s("Khan Academy", "khanacademy.org", "https://www.khanacademy.org/", "Free world-class math, science, economics, and computing lessons.", 2, 99),
            s("Coursera", "coursera.org", "https://www.coursera.org/", "University courses, professional certificates, and degrees from top institutions.", 3, 97),
            s("edX", "edx.org", "https://www.edx.org/", "MIT, Harvard, and global university MOOCs and MicroMasters programs.", 4, 97),
            s("MIT OpenCourseWare", "ocw.mit.edu", "https://ocw.mit.edu/", "Free complete MIT lecture notes, exams, and videos across 2,500+ courses.", 5, 99),
            s("Britannica", "britannica.com", "https://www.britannica.com/", "Fact-checked encyclopedic biographies, history, and academic essays.", 6, 98),
            s("TutorialsPoint", "tutorialspoint.com", "https://www.tutorialspoint.com/", "Structured study guides for CS, engineering, math, and professional skills.", 7, 96),
            s("W3Schools", "w3schools.com", "https://www.w3schools.com/", "Interactive web and programming courses with instant code sandboxes.", 8, 97),
            s("GeeksforGeeks", "geeksforgeeks.org", "https://www.geeksforgeeks.org/", "Computer science fundamentals, GATE prep, and programming courses.", 9, 97),
            s("freeCodeCamp", "freecodecamp.org", "https://www.freecodecamp.org/", "Zero-cost interactive coding curriculum and technical handbooks.", 10, 98),
            s("Udemy", "udemy.com", "https://www.udemy.com/", "Practical video courses on software, design, business, and languages.", 11, 95),
            s("NPTEL", "nptel.ac.in", "https://nptel.ac.in/", "Free IIT & IISc engineering, science, and humanities university lectures.", 12, 96, "India"),
            s("Stanford Online", "online.stanford.edu", "https://online.stanford.edu/free-courses", "Open courses and lectures from Stanford University faculty.", 13, 97),
            s("OpenStax", "openstax.org", "https://openstax.org/subjects", "Free peer-reviewed college textbooks for physics, calculus, biology, and more.", 14, 97),
            s("TED-Ed", "ed.ted.com", "https://ed.ted.com/", "Animated educational lessons and curiosity-driven explainers.", 15, 95),
            s("Brilliant", "brilliant.org", "https://brilliant.org/", "Interactive visual problem solving for math, logic, AI, and physics.", 16, 94),
            s("Quizlet", "quizlet.com", "https://quizlet.com/", "Flashcards, spaced-repetition study sets, and exam practice tools.", 17, 94),
            s("Wolfram MathWorld", "mathworld.wolfram.com", "https://mathworld.wolfram.com/", "Authoritative mathematics encyclopedia with proofs and formulas.", 18, 96),
            s("LinkedIn Learning", "linkedin.com", "https://www.linkedin.com/learning/", "Career, business, leadership, and software skill courses.", 19, 95),
            s("BYJU'S Learning", "byjus.com", "https://byjus.com/", "K-12 math, science notes, and competitive exam study material.", 20, 91, "India"),
            s("Class Central", "classcentral.com", "https://www.classcentral.com/", "Search engine comparing 200,000+ free and paid online university courses.", 21, 95),
            s("Google Scholar", "scholar.google.com", "https://scholar.google.com/", "Academic literature index across journals, theses, and books.", 22, 98)
        ),

        PivaVerticalId.SPORTS to listOf(
            s("ESPN", "espn.com", "https://www.espn.com/", "Live scores, standings, highlights, and breaking news across all global sports.", 1, 99),
            s("ESPNcricinfo", "espncricinfo.com", "https://www.espncricinfo.com/", "Live ball-by-ball cricket scores, IPL, ICC tournaments, and player stats.", 2, 99),
            s("CricTracker", "crictracker.com", "https://www.crictracker.com/", "Live cricket match updates, fantasy tips, schedules, and cricket news.", 3, 95),
            s("Cricbuzz", "cricbuzz.com", "https://www.cricbuzz.com/", "Fast live cricket scorecards, commentary, rankings, and series schedules.", 4, 98, "South Asia"),
            s("BBC Sport", "bbc.com", "https://www.bbc.com/sport", "Live Premier League, Champions League, cricket, F1, and tennis coverage.", 5, 98),
            s("Sky Sports", "skysports.com", "https://www.skysports.com/", "Live football scores, transfer news, F1, boxing, and golf reports.", 6, 97),
            s("Flashscore", "flashscore.com", "https://www.flashscore.com/", "Ultra-fast real-time scores across 35+ sports and 6,000+ competitions.", 7, 96),
            s("SofaScore", "sofascore.com", "https://www.sofascore.com/", "Live match analytics, player heatmaps, ratings, and live standings.", 8, 96),
            s("Goal.com", "goal.com", "https://www.goal.com/", "Global football breaking news, fixtures, tables, and live match trackers.", 9, 95),
            s("ICC Cricket", "icc-cricket.com", "https://www.icc-cricket.com/", "Official International Cricket Council rankings, fixtures, and World Cup stats.", 10, 97),
            s("Premier League", "premierleague.com", "https://www.premierleague.com/", "Official English Premier League tables, fixtures, and player stats.", 11, 97),
            s("UEFA Champions League", "uefa.com", "https://www.uefa.com/uefachampionsleague/", "Official European football standings, fixtures, and match highlights.", 12, 97),
            s("FIFA", "fifa.com", "https://www.fifa.com/", "Official World Cup rankings, international fixtures, and football news.", 13, 97),
            s("NBA", "nba.com", "https://www.nba.com/games", "Official live NBA box scores, standings, stats, and game schedules.", 14, 97),
            s("Formula 1", "formula1.com", "https://www.formula1.com/", "Official F1 live timing, driver & constructor standings, and race calendar.", 15, 97),
            s("ATP Tour Tennis", "atptour.com", "https://www.atptour.com/en/scores", "Official men's tennis live scores, rankings, and tournament draws.", 16, 95),
            s("Transfermarkt", "transfermarkt.com", "https://www.transfermarkt.com/", "Football player market values, transfer rumors, and club squad statistics.", 17, 95),
            s("The Athletic", "nytimes.com", "https://www.nytimes.com/athletic/", "Deep sports journalism across football, NBA, NFL, and global leagues.", 18, 95),
            s("Olympic Games", "olympics.com", "https://olympics.com/", "Official Olympic schedules, athlete profiles, and medal tables.", 19, 96),
            s("Sportskeeda", "sportskeeda.com", "https://www.sportskeeda.com/", "Live cricket, football, esports, MMA, and wrestling updates.", 20, 93)
        ),

        PivaVerticalId.SOCIAL to listOf(
            s("LinkedIn", "linkedin.com", "https://www.linkedin.com/feed/", "Trusted professional network for posts, industry articles, companies, and hiring.", 1, 99),
            s("YouTube", "youtube.com", "https://www.youtube.com/", "Global video platform for tutorials, news streams, podcasts, and creators.", 2, 99),
            s("Reddit", "reddit.com", "https://www.reddit.com/", "Community discussions, product reviews, tech Q&A, and live threads.", 3, 98),
            s("X (Twitter)", "x.com", "https://x.com/explore", "Real-time public posts, breaking news threads, and official announcements.", 4, 97),
            s("Facebook", "facebook.com", "https://www.facebook.com/", "Public pages, community groups, local businesses, and live events.", 5, 96),
            s("Threads", "threads.net", "https://www.threads.net/", "Public real-time text conversations from creators, journalists, and brands.", 6, 95),
            s("TikTok", "tiktok.com", "https://www.tiktok.com/discover", "Short-form video discovery, tutorials, reviews, and live trends.", 7, 96),
            s("Instagram", "instagram.com", "https://www.instagram.com/", "Visual stories, reels, creator portfolios, and brand announcements.", 8, 96),
            s("Hacker News", "news.ycombinator.com", "https://news.ycombinator.com/", "High-signal engineering, startup, and science discussions.", 9, 97),
            s("Quora", "quora.com", "https://www.quora.com/", "Expert and community-written answers across careers, science, and life.", 10, 94),
            s("Medium", "medium.com", "https://medium.com/", "Independent essays, software blogs, and deep-dive publications.", 11, 95),
            s("Substack", "substack.com", "https://substack.com/discover", "Independent newsletters by journalists, economists, and researchers.", 12, 95),
            s("Bluesky", "bsky.app", "https://bsky.app/", "Open decentralized social feed for science, tech, and real-time news.", 13, 94),
            s("Mastodon", "mastodon.social", "https://mastodon.social/explore", "Federated ad-free community discussions and open-source updates.", 14, 93),
            s("Stack Exchange", "stackexchange.com", "https://stackexchange.com/", "Network of 170+ expert Q&A communities across math, physics, and tech.", 15, 97),
            s("GitHub Discussions", "github.com", "https://github.com/explore", "Open-source developer community discussions and project announcements.", 16, 97),
            s("Pinterest", "pinterest.com", "https://www.pinterest.com/", "Visual discovery boards for design, recipes, fashion, and DIY ideas.", 17, 94),
            s("Product Hunt", "producthunt.com", "https://www.producthunt.com/", "Daily launches of new apps, AI tools, and startups with maker Q&A.", 18, 95),
            s("Discord Discover", "discord.com", "https://discord.com/servers", "Public community servers for coding, study groups, and gaming.", 19, 93),
            s("Twitch", "twitch.tv", "https://www.twitch.tv/directory", "Live interactive streams for gaming, coding, and creator broadcasts.", 20, 94)
        ),

        PivaVerticalId.JOBS to listOf(
            s("LinkedIn Jobs", "linkedin.com", "https://www.linkedin.com/jobs/", "World's #1 trusted platform for verified jobs, company insights, and professional posts.", 1, 99),
            s("Indeed", "indeed.com", "https://www.indeed.com/", "High-volume global job search aggregator, salaries, and company reviews.", 2, 98),
            s("Glassdoor", "glassdoor.com", "https://www.glassdoor.com/", "Verified employee reviews, interview questions, and salary transparency.", 3, 97),
            s("Wellfound (AngelList)", "wellfound.com", "https://wellfound.com/jobs", "Startup jobs with upfront salary and equity ranges directly from founders.", 4, 95),
            s("Naukri", "naukri.com", "https://www.naukri.com/", "Leading Indian job portal for IT, engineering, finance, and management roles.", 5, 96, "India"),
            s("MeroJob", "merojob.com", "https://merojob.com/", "Nepal's top career portal for corporate, NGO, and tech job openings.", 6, 94, "Nepal"),
            s("Levels.fyi", "levels.fyi", "https://www.levels.fyi/", "Verified software engineering compensation bands and career ladders.", 7, 96),
            s("RemoteOK", "remoteok.com", "https://remoteok.com/", "Global remote engineering, design, and product job board.", 8, 94),
            s("We Work Remotely", "weworkremotely.com", "https://weworkremotely.com/", "Curated remote tech and marketing jobs worldwide.", 9, 94),
            s("Y Combinator Jobs", "workatastartup.com", "https://www.workatastartup.com/", "Direct applications to Y Combinator-backed high-growth startups.", 10, 96),
            s("Upwork", "upwork.com", "https://www.upwork.com/", "Global freelance marketplace for engineering, design, and consulting.", 11, 95),
            s("Fiverr", "fiverr.com", "https://www.fiverr.com/", "Project-based freelance services across digital skills and creative media.", 12, 94),
            s("Monster", "monster.com", "https://www.monster.com/", "Resume guides, job listings, and career advancement advice.", 13, 93),
            s("ZipRecruiter", "ziprecruiter.com", "https://www.ziprecruiter.com/", "Fast employer matching and salary estimates across industries.", 14, 93),
            s("Dice", "dice.com", "https://www.dice.com/", "Dedicated technology, cybersecurity, and software engineering job board.", 15, 93),
            s("KumariJob", "kumarijob.com", "https://www.kumarijob.com/", "Active Nepal recruitment platform for freshers and experienced hires.", 16, 91, "Nepal"),
            s("ReliefWeb Jobs", "reliefweb.int", "https://reliefweb.int/jobs", "UN and international humanitarian/NGO career opportunities worldwide.", 17, 95),
            s("USAJOBS", "usajobs.gov", "https://www.usajobs.gov/", "Official U.S. federal government job announcements and internships.", 18, 96),
            s("Internshala", "internshala.com", "https://internshala.com/", "Student internships, fresher jobs, and skill trainings.", 19, 93, "India"),
            s("Handshake", "joinhandshake.com", "https://joinhandshake.com/", "University graduate hiring network and early-career internships.", 20, 94)
        ),

        PivaVerticalId.BUSINESS to listOf(
            s("LinkedIn Business", "linkedin.com", "https://www.linkedin.com/pulse/", "Executive posts, company pages, B2B leadership insights, and market analysis.", 1, 99),
            s("Forbes", "forbes.com", "https://www.forbes.com/business/", "Global business rankings, entrepreneurship, startups, and leadership.", 2, 97),
            s("Harvard Business Review", "hbr.org", "https://hbr.org/", "Management strategy, organizational leadership, and business case studies.", 3, 98),
            s("Bloomberg Business", "bloomberg.com", "https://www.bloomberg.com/businessweek", "Corporate strategy, global supply chains, and industry trends.", 4, 98),
            s("CNBC Business", "cnbc.com", "https://www.cnbc.com/business/", "Live earnings, CEO interviews, and corporate news.", 5, 98),
            s("Crunchbase", "crunchbase.com", "https://www.crunchbase.com/", "Startup funding rounds, investors, acquisitions, and company profiles.", 6, 97),
            s("TechCrunch", "techcrunch.com", "https://techcrunch.com/", "Venture capital, startup launches, and technology business reporting.", 7, 97),
            s("Reuters Business", "reuters.com", "https://www.reuters.com/business/", "Global corporate filings, M&A news, and earnings reports.", 8, 98),
            s("Financial Times", "ft.com", "https://www.ft.com/companies", "International business journalism and boardroom analysis.", 9, 97),
            s("The Economist", "economist.com", "https://www.economist.com/business", "Macro business trends, trade, and global economic analysis.", 10, 97),
            s("Business Insider", "businessinsider.com", "https://www.businessinsider.com/", "Tech giants, retail, leadership, and modern economy reporting.", 11, 95),
            s("Fast Company", "fastcompany.com", "https://www.fastcompany.com/", "Innovation, design-led businesses, and workplace trends.", 12, 94),
            s("Inc.com", "inc.com", "https://www.inc.com/", "Small business playbooks, founder guides, and fast-growing companies.", 13, 94),
            s("Entrepreneur", "entrepreneur.com", "https://www.entrepreneur.com/", "Startup guides, franchising, and small-business growth tactics.", 14, 93),
            s("SEC EDGAR", "sec.gov", "https://www.sec.gov/edgar/searchedgar/companysearch", "Official public company 10-K, 10-Q, and S-1 corporate filings.", 15, 99),
            s("Statista", "statista.com", "https://www.statista.com/", "Industry statistics, market size charts, and consumer research.", 16, 96),
            s("McKinsey Insights", "mckinsey.com", "https://www.mckinsey.com/featured-insights", "Global industry research reports on AI, retail, energy, and finance.", 17, 96),
            s("Y Combinator Library", "ycombinator.com", "https://www.ycombinator.com/library", "Practical startup advice on product-market fit, sales, and fundraising.", 18, 96),
            s("Mint Business", "livemint.com", "https://www.livemint.com/companies", "South Asian enterprise news, startups, and corporate governance.", 19, 95, "India"),
            s("Moneycontrol Business", "moneycontrol.com", "https://www.moneycontrol.com/news/business/", "Real-time corporate announcements, earnings, and economy coverage.", 20, 95, "India")
        )
    )

    private val universalTrustedReferenceFallback: List<VerticalTrafficSite> = listOf(
        s("Wikipedia", "en.wikipedia.org", "https://en.wikipedia.org/", "Global open encyclopedia with verified references across every subject.", 1, 98),
        s("LinkedIn", "linkedin.com", "https://www.linkedin.com/pulse/", "Trusted professional posts, expert guides, and industry updates.", 2, 97),
        s("BBC", "bbc.com", "https://www.bbc.com/", "Global reporting, explainers, and multimedia coverage.", 3, 97),
        s("Reuters", "reuters.com", "https://www.reuters.com/", "Independent global news and industry intelligence.", 4, 97),
        s("Britannica", "britannica.com", "https://www.britannica.com/", "Fact-checked encyclopedic knowledge and historical background.", 5, 96),
        s("YouTube", "youtube.com", "https://www.youtube.com/", "Live video tutorials, documentaries, and expert explainers.", 6, 96),
        s("Reddit", "reddit.com", "https://www.reddit.com/", "Real user discussions, recommendations, and community guides.", 7, 95),
        s("Medium", "medium.com", "https://medium.com/", "Long-form domain expert essays and practical tutorials.", 8, 93),
        s("Stack Overflow", "stackoverflow.com", "https://stackoverflow.com/", "Technical answers and engineering best practices.", 9, 95),
        s("GitHub", "github.com", "https://github.com/", "Open-source tools, datasets, and documentation.", 10, 95),
        s("Google Scholar", "scholar.google.com", "https://scholar.google.com/", "Peer-reviewed papers, citations, and academic literature.", 11, 96),
        s("arXiv", "arxiv.org", "https://arxiv.org/", "Open-access scientific preprints across CS, physics, and economics.", 12, 95),
        s("Statista", "statista.com", "https://www.statista.com/", "Verified market statistics, charts, and sector forecasts.", 13, 94),
        s("Our World in Data", "ourworldindata.org", "https://ourworldindata.org/", "Research and interactive data on global progress and trends.", 14, 96),
        s("The Guardian", "theguardian.com", "https://www.theguardian.com/", "Open international journalism and in-depth features.", 15, 94),
        s("CNBC", "cnbc.com", "https://www.cnbc.com/", "Market impact, economics, and global business updates.", 16, 95),
        s("Forbes", "forbes.com", "https://www.forbes.com/", "Industry leader rankings, analysis, and buyer guides.", 17, 93),
        s("World Bank Open Data", "data.worldbank.org", "https://data.worldbank.org/", "Global socioeconomic indicators and country profiles.", 18, 95),
        s("Internet Archive", "archive.org", "https://archive.org/", "Open digital library of books, papers, media, and web archives.", 19, 94),
        s("Coursera", "coursera.org", "https://www.coursera.org/", "University-backed guides and structured learning paths.", 20, 93)
    )

    /**
     * Returns 20-30 traffic-ranked authoritative websites for ANY of the 50 PivaVerticalId topics.
     * Combines curated high-traffic directories, approved Source Registry entries for that vertical,
     * and topic-scoped authoritative portals so every single vertical always delivers >= 20 live sites.
     */
    fun getTopSitesForVertical(vertical: PivaVerticalId, desiredCount: Int = 25): List<WebsiteSearchResult> {
        val seenDomains = LinkedHashSet<String>()
        val combined = mutableListOf<VerticalTrafficSite>()

        // 1. Curated live-traffic directory for this exact vertical
        coreDirectories[vertical].orEmpty().forEach { site ->
            val key = site.domain.lowercase(Locale.US).removePrefix("www.")
            if (seenDomains.add(key)) combined += site
        }

        // 1b. Curated entries from the 65-Category Master Web Directory mapped to this vertical
        PivaMasterDirectoryEngine.getSitesForVerticalId(vertical, limit = desiredCount).forEach { mSite ->
            if (combined.size >= desiredCount) return@forEach
            val key = mSite.domain.lowercase(Locale.US).removePrefix("www.")
            if (seenDomains.add(key)) {
                combined += VerticalTrafficSite(
                    name = mSite.brandName,
                    domain = mSite.domain,
                    url = mSite.url,
                    summary = "${mSite.brandName} — Curated #${mSite.rankInCategory} in ${mSite.categoryName} (${mSite.hostPath}).",
                    trafficRankLabel = "Top #${combined.size + 1} Traffic",
                    trafficScore = (97 - (mSite.rankInCategory / 8)).coerceIn(85, 98),
                    regionTag = when {
                        key.endsWith(".np") -> "Nepal"
                        key.endsWith(".in") -> "India"
                        else -> "Global"
                    }
                )
            }
        }

        // 2. Approved Source Registry entries registered for this vertical (ensures all 50 verticals have rich bespoke sources!)
        PivaSourceRegistryStore.getApprovedSourcesForVertical(vertical).forEach { src ->
            val key = src.domain.lowercase(Locale.US).removePrefix("www.")
            if (seenDomains.add(key)) {
                val baseUrl = src.seedUrl.ifBlank {
                    if (src.domain.startsWith("http")) src.domain else "https://${src.domain}/"
                }
                combined += VerticalTrafficSite(
                    name = src.name,
                    domain = src.domain,
                    url = baseUrl,
                    summary = "${src.name} — Verified ${vertical.displayName} authority (${src.accessMethod.label}) covering live ${vertical.shortLabel.lowercase(Locale.US)} resources.",
                    trafficRankLabel = "Top #${combined.size + 1} Traffic",
                    trafficScore = (src.reliabilityScore * 100.0).toInt().coerceIn(82, 99),
                    regionTag = if (src.supportedLanguages.contains("ne")) "Nepal" else if (src.supportedLanguages.contains("hi")) "India" else "Global"
                )
            }
        }

        // 2b. Vertical-specific authorityDomains from PivaUniversalVerticalRegistry for all 50 topics
        PivaUniversalVerticalRegistry.verticalRegistry[vertical]?.authorityDomains.orEmpty().forEach { dom ->
            val key = dom.lowercase(Locale.US).removePrefix("www.").trim()
            if (key.isNotBlank() && seenDomains.add(key)) {
                val prettyName = key.substringBefore('.').replaceFirstChar { it.uppercase() }
                combined += VerticalTrafficSite(
                    name = prettyName,
                    domain = key,
                    url = "https://$key/",
                    summary = "$prettyName — High-traffic ${vertical.displayName} source for ${vertical.shortLabel.lowercase(Locale.US)} guides and live updates.",
                    trafficRankLabel = "Top #${combined.size + 1} Traffic",
                    trafficScore = (92 - combined.size / 3).coerceIn(82, 94),
                    regionTag = "Global"
                )
            }
        }

        // 3. Related group sibling directories if still under 20 (e.g., AI_ML draws from Coding/Research; Fashion/Beauty draws from Ecommerce)
        if (combined.size < 20) {
            val siblingVerticals = when (vertical) {
                PivaVerticalId.AI_ML, PivaVerticalId.CYBERSECURITY, PivaVerticalId.TECHNOLOGY, PivaVerticalId.SOFTWARE ->
                    listOf(PivaVerticalId.CODING, PivaVerticalId.BUSINESS, PivaVerticalId.NEWS)
                PivaVerticalId.FASHION, PivaVerticalId.BEAUTY, PivaVerticalId.HOME_DIY, PivaVerticalId.AUTOMOTIVE ->
                    listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.SOCIAL, PivaVerticalId.NEWS)
                PivaVerticalId.INSURANCE, PivaVerticalId.REAL_ESTATE, PivaVerticalId.MARKETING, PivaVerticalId.LEGAL_SERVICES ->
                    listOf(PivaVerticalId.FINANCE, PivaVerticalId.BUSINESS, PivaVerticalId.JOBS)
                PivaVerticalId.RESEARCH, PivaVerticalId.DATASETS, PivaVerticalId.HISTORY, PivaVerticalId.LANGUAGE ->
                    listOf(PivaVerticalId.EDUCATION, PivaVerticalId.CODING, PivaVerticalId.NEWS)
                else -> listOf(PivaVerticalId.NEWS, PivaVerticalId.EDUCATION, PivaVerticalId.SOCIAL)
            }
            for (sib in siblingVerticals) {
                if (combined.size >= desiredCount) break
                coreDirectories[sib].orEmpty().forEach { site ->
                    if (combined.size >= desiredCount) return@forEach
                    val key = site.domain.lowercase(Locale.US).removePrefix("www.")
                    if (seenDomains.add(key)) {
                        combined += site.copy(
                            trafficRankLabel = "Top #${combined.size + 1} Traffic",
                            trafficScore = (site.trafficScore - 5).coerceAtLeast(80)
                        )
                    }
                }
            }
        }

        // 4. Fill to at least 20 using universal trusted references
        if (combined.size < 20) {
            universalTrustedReferenceFallback.forEach { site ->
                if (combined.size >= 22) return@forEach
                val key = site.domain.lowercase(Locale.US).removePrefix("www.")
                if (seenDomains.add(key)) {
                    combined += site.copy(trafficRankLabel = "Top #${combined.size + 1} Traffic")
                }
            }
        }

        return combined.take(desiredCount.coerceIn(20, 30)).mapIndexed { idx, item ->
            val rankNum = idx + 1
            val auth = (item.trafficScore / 100.0).coerceIn(0.75, 0.99)
            val totalScore = (99.0 - idx * 0.9).coerceAtLeast(70.0)
            WebsiteSearchResult(
                id = "vdir_${vertical.id}_${item.domain.hashCode()}_$rankNum",
                title = "${item.name} — ${vertical.displayName}",
                url = item.url,
                domain = item.domain,
                snippet = "${item.summary} (${item.trafficRankLabel} • ${item.regionTag})",
                sourceNode = "${vertical.shortLabel} Top Traffic Directory",
                faviconUrl = "https://${item.domain}/favicon.ico",
                tags = listOf(vertical.shortLabel, "Top #$rankNum Traffic", item.regionTag).distinct(),
                publishedHint = "Live Verified Source",
                score = ScoreBreakdown(
                    bm25Score = 1.0,
                    titleMatchBoost = 1.0,
                    domainAuthority = auth,
                    metaDescriptionScore = 1.0,
                    matchedTerms = listOf(vertical.shortLabel.lowercase(Locale.US)),
                    trustScorePercent = item.trafficScore,
                    totalScore = totalScore
                )
            )
        }
    }

    /**
     * Functional live crawl over the top traffic sites in a chosen vertical so the user immediately
     * receives live crawled headlines, descriptions, OpenGraph thumbnails, and extracted facts.
     */
    suspend fun liveCrawlVerticalTopSites(
        vertical: PivaVerticalId,
        queryHint: String = "",
        maxSitesToCrawl: Int = 8
    ): Pair<List<WebsiteSearchResult>, Int> {
        val baseSites = getTopSitesForVertical(vertical, desiredCount = 25)
        val effectiveQuery = queryHint.trim().ifBlank { vertical.displayName }
        val (enriched, snapshots) = runCatching {
            PivaLiveWebSearchCrawler.crawlAndEnrichTopWebsites(
                rawQuery = effectiveQuery,
                candidates = baseSites,
                maxPagesToCrawl = maxSitesToCrawl
            )
        }.getOrDefault(baseSites to emptyList())
        return enriched to snapshots.size
    }
}

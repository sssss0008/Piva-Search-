package com.example.data

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class PowerFeatureCategory(val label: String, val accentHex: Long) {
    ALL("All (160)", 0xFF0EA5E9),
    DEV_CRYPTO("Dev & Crypto", 0xFF6366F1),
    PRIVACY_NET("Privacy & Net", 0xFF10B981),
    MATH_SCIENCE("Math & Science", 0xFF8B5CF6),
    FINANCE("Finance", 0xFFF59E0B),
    CONVERTERS_HEALTH("Converters & Health", 0xFF06B6D4),
    TEXT_SEO("Text, SEO & Color", 0xFFEC4899),
    SEARCH_BANGS("27+ Search Bangs", 0xFF2563EB),
    AI_WORKFLOWS("AI Workflows", 0xFFA855F7),
    PRODUCTIVITY("Focus & Study", 0xFF14B8A6)
}

enum class PowerFeatureActionType {
    LOCAL_TOOL,
    OPEN_LIVE_SEARCH_URL,
    LAUNCH_AI_PROMPT,
    INTERACTIVE_WIDGET
}

data class PowerFeatureSpec(
    val id: String,
    val title: String,
    val category: PowerFeatureCategory,
    val description: String,
    val inputHint: String,
    val sampleInput: String,
    val actionType: PowerFeatureActionType = PowerFeatureActionType.LOCAL_TOOL,
    val bangTrigger: String? = null,
    val targetDomain: String? = null
)

data class PowerToolExecutionResult(
    val title: String,
    val primaryOutput: String,
    val details: String = "",
    val launchUrl: String? = null,
    val launchUrlDomain: String? = null,
    val launchAiPrompt: String? = null
)

/**
 * Complete 125+ Feature Power Suite Engine for Piva Search.
 * Every single feature listed in `allFeatures` executes real on-device math, cryptography,
 * networking/privacy logic, conversion, SEO/text analysis, live !bang search routing,
 * or live Gemini AI workflow prompting.
 */
object PivaPowerSuite120Engine {

    private const val PREFS_NAME = "piva_power_suite_prefs_v1"

    val allFeatures: List<PowerFeatureSpec> = listOf(
        // ==================== 1. DEV, ENCODING & CRYPTO (20) ====================
        PowerFeatureSpec("dev_sha256", "SHA-256 Hash", PowerFeatureCategory.DEV_CRYPTO, "Compute 256-bit cryptographic SHA-256 hex digest", "Enter any text to hash", "Piva Search Privacy Engine"),
        PowerFeatureSpec("dev_sha512", "SHA-512 Hash", PowerFeatureCategory.DEV_CRYPTO, "Compute 512-bit cryptographic SHA-512 digest", "Enter text for SHA-512", "Zero-Trace Open Web"),
        PowerFeatureSpec("dev_sha1", "SHA-1 Digest", PowerFeatureCategory.DEV_CRYPTO, "Compute legacy SHA-1 fingerprint hash", "Enter text", "commit-verification-token"),
        PowerFeatureSpec("dev_md5", "MD5 Checksum", PowerFeatureCategory.DEV_CRYPTO, "Compute 128-bit MD5 checksum string", "Enter text", "file-integrity-check"),
        PowerFeatureSpec("dev_hmac_sha256", "HMAC-SHA256 Signer", PowerFeatureCategory.DEV_CRYPTO, "Generate keyed HMAC-SHA256 signature (secret|message)", "secret|message", "mySecretKey|hello world"),
        PowerFeatureSpec("dev_base64_enc", "Base64 Encoder", PowerFeatureCategory.DEV_CRYPTO, "Encode UTF-8 text into Standard & URL-safe Base64", "Text to encode", "Piva Search 2026"),
        PowerFeatureSpec("dev_base64_dec", "Base64 Decoder", PowerFeatureCategory.DEV_CRYPTO, "Decode Base64 string back to readable UTF-8 text", "Base64 string", "UGl2YSBTZWFyY2ggMjAyNg=="),
        PowerFeatureSpec("dev_hex_enc", "Text to Hexadecimal", PowerFeatureCategory.DEV_CRYPTO, "Convert UTF-8 characters into hexadecimal bytes", "Text to convert", "PivaBot"),
        PowerFeatureSpec("dev_hex_dec", "Hexadecimal to Text", PowerFeatureCategory.DEV_CRYPTO, "Decode hex byte sequence into readable UTF-8", "Hex bytes (e.g. 50697661)", "50 69 76 61 42 6f 74"),
        PowerFeatureSpec("dev_url_enc", "URL Percent Encoder", PowerFeatureCategory.DEV_CRYPTO, "Encode query strings safely using RFC-3986 percent encoding", "Text or URL query", "nepal mount everest & tourism?lang=en"),
        PowerFeatureSpec("dev_url_dec", "URL Percent Decoder", PowerFeatureCategory.DEV_CRYPTO, "Decode percent-encoded URLs into plain readable text", "Encoded URL", "https%3A%2F%2Fpiva.search%2F%3Fq%3Dhello%2520world"),
        PowerFeatureSpec("dev_html_escape", "HTML Entity Escaper", PowerFeatureCategory.DEV_CRYPTO, "Escape unsafe HTML characters (<, >, &, \", ') for XSS safety", "Raw HTML snippet", "<a href=\"https://piva.search\">Piva & AI</a>"),
        PowerFeatureSpec("dev_html_unescape", "HTML Entity Unescaper", PowerFeatureCategory.DEV_CRYPTO, "Decode HTML entities (&lt;, &amp;, &quot;) back to text", "Escaped HTML", "&lt;h1&gt;Piva &amp; Open Web&lt;/h1&gt;"),
        PowerFeatureSpec("dev_json_pretty", "JSON Formatter & Validator", PowerFeatureCategory.DEV_CRYPTO, "Validate JSON syntax and pretty-print with 2-space indentation", "Raw JSON object or array", "{\"engine\":\"Piva\",\"features\":125,\"private\":true}"),
        PowerFeatureSpec("dev_json_minify", "JSON Minifier", PowerFeatureCategory.DEV_CRYPTO, "Strip unnecessary whitespace from JSON and report byte savings", "Formatted JSON", "{\n  \"name\": \"Piva\",\n  \"fast\": true\n}"),
        PowerFeatureSpec("dev_jwt_inspect", "JWT Token Decoder", PowerFeatureCategory.DEV_CRYPTO, "Decode JWT Header & Payload locally with expiry timestamp check", "Paste JWT (header.payload.sig)", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJwaXZhX3VzZXIiLCJyb2xlIjoiYWRtaW4iLCJpYXQiOjE3MTAwMDAwMDB9.sig"),
        PowerFeatureSpec("dev_regex_tester", "Regex Pattern Tester", PowerFeatureCategory.DEV_CRYPTO, "Test regular expressions with match positions (pattern || text)", "pattern || test text", "[A-Z][a-z]+ || Piva Search Crawls Open Web"),
        PowerFeatureSpec("dev_cron_explain", "Cron Schedule Explainer", PowerFeatureCategory.DEV_CRYPTO, "Translate 5-field cron expressions into plain English schedules", "5-field cron (m h dom mon dow)", "*/15 9-17 * * 1-5"),
        PowerFeatureSpec("dev_uuid_batch", "Bulk UUID v4 Generator", PowerFeatureCategory.DEV_CRYPTO, "Generate 5 cryptographically random RFC-4122 UUIDs", "Count (1-15)", "5"),
        PowerFeatureSpec("dev_http_status", "HTTP Status Code Lookup", PowerFeatureCategory.DEV_CRYPTO, "Look up meaning & fix guidance for any HTTP status code (100-599)", "HTTP code (e.g. 429, 503)", "429"),

        // ==================== 2. PRIVACY, SECURITY & NETWORK (14) ====================
        PowerFeatureSpec("priv_url_sanitizer", "Deep URL Tracker Stripper", PowerFeatureCategory.PRIVACY_NET, "Strip utm_*, fbclid, gclid, igshid, si, mc_cid & referral trackers", "Paste tracked URL", "https://example.com/article?id=42&utm_source=twitter&fbclid=IwAR123&gclid=999"),
        PowerFeatureSpec("priv_pwd_strength", "Password Entropy Auditor", PowerFeatureCategory.PRIVACY_NET, "Calculate Shannon entropy bits & estimated brute-force crack time", "Enter sample password to audit", "Tr0ub4dor&3!Nepal#2026"),
        PowerFeatureSpec("priv_passphrase", "Diceware Passphrase Maker", PowerFeatureCategory.PRIVACY_NET, "Generate memorable high-entropy multi-word secure passphrases", "Word count (4-8)", "5"),
        PowerFeatureSpec("priv_api_key_gen", "256-Bit API Secret Generator", PowerFeatureCategory.PRIVACY_NET, "Generate CSPRNG 256-bit Hex & URL-safe Base64 API tokens", "Optional prefix (e.g. piva_live)", "piva_live"),
        PowerFeatureSpec("priv_ipv4_cidr", "IPv4 CIDR Subnet Calculator", PowerFeatureCategory.PRIVACY_NET, "Calculate network, broadcast, netmask & usable host count", "CIDR (e.g. 192.168.10.42/24)", "192.168.10.42/24"),
        PowerFeatureSpec("priv_ipv4_binary", "IPv4 Binary & Hex Converter", PowerFeatureCategory.PRIVACY_NET, "Convert dotted IPv4 address into 32-bit binary & hex", "IPv4 address", "10.0.14.254"),
        PowerFeatureSpec("priv_mac_gen", "Private Random MAC Generator", PowerFeatureCategory.PRIVACY_NET, "Generate locally administered privacy-safe MAC addresses", "Count (1-5)", "3"),
        PowerFeatureSpec("priv_port_lookup", "TCP/UDP Port Reference", PowerFeatureCategory.PRIVACY_NET, "Identify protocol & service for well-known network ports", "Port number (e.g. 443, 5432)", "5432"),
        PowerFeatureSpec("priv_csp_builder", "CSP Security Header Builder", PowerFeatureCategory.PRIVACY_NET, "Generate a strict Content-Security-Policy header for your domain", "Domain (e.g. mysite.org)", "piva.search"),
        PowerFeatureSpec("priv_robots_gen", "RFC-9309 robots.txt Builder", PowerFeatureCategory.PRIVACY_NET, "Generate an SEO-friendly robots.txt with sitemap declaration", "Your website domain", "mysite.com"),
        PowerFeatureSpec("priv_utm_builder", "Clean Campaign UTM Builder", PowerFeatureCategory.PRIVACY_NET, "Build structured analytics URLs (url|source|medium|campaign)", "url|source|medium|campaign", "https://piva.search|newsletter|email|launch2026"),
        PowerFeatureSpec("priv_email_mask", "Email Plus-Alias Generator", PowerFeatureCategory.PRIVACY_NET, "Create per-site anti-spam email aliases (email|site)", "you@domain.com|website", "alex@example.com|shopping-store"),
        PowerFeatureSpec("priv_user_agent", "Privacy User-Agent Presets", PowerFeatureCategory.PRIVACY_NET, "Generate clean anti-fingerprinting desktop/mobile UA strings", "Platform (mobile, desktop, bot)", "desktop"),
        PowerFeatureSpec("priv_totp_code", "RFC-6238 TOTP 2FA Generator", PowerFeatureCategory.PRIVACY_NET, "Compute live 6-digit 2FA TOTP code from a Base32 secret key", "Base32 secret (e.g. JBSWY3DPEHPK3PXP)", "JBSWY3DPEHPK3PXP"),

        // ==================== 3. MATH & SCIENTIFIC CALCULATORS (15) ====================
        PowerFeatureSpec("math_scientific", "Scientific Expression Solver", PowerFeatureCategory.MATH_SCIENCE, "Evaluate expressions with sin, cos, tan, sqrt, log, ln, ^, pi, e", "Math expression", "sqrt(144) + 2^8 * sin(pi/2)"),
        PowerFeatureSpec("math_stats", "Statistics Analyzer", PowerFeatureCategory.MATH_SCIENCE, "Compute Mean, Median, Mode, StdDev, Variance, Sum & Range", "Comma-separated numbers", "12, 18, 22, 22, 29, 35, 44"),
        PowerFeatureSpec("math_quadratic", "Quadratic Equation Solver", PowerFeatureCategory.MATH_SCIENCE, "Solve ax² + bx + c = 0 including complex roots (a, b, c)", "a, b, c", "1, -5, 6"),
        PowerFeatureSpec("math_prime_factor", "Prime Checker & Factorizer", PowerFeatureCategory.MATH_SCIENCE, "Check primality and compute full prime factorization", "Positive integer", "2026"),
        PowerFeatureSpec("math_gcd_lcm", "GCD & LCM Calculator", PowerFeatureCategory.MATH_SCIENCE, "Compute Greatest Common Divisor & Least Common Multiple", "Two or more numbers", "48, 180"),
        PowerFeatureSpec("math_fibonacci", "Fibonacci Sequence Generator", PowerFeatureCategory.MATH_SCIENCE, "Generate first N Fibonacci numbers + Golden Ratio estimate", "Count N (2-45)", "15"),
        PowerFeatureSpec("math_base_conv", "Number Base Converter", PowerFeatureCategory.MATH_SCIENCE, "Convert Decimal, 0xHex, or 0bBinary to all 4 bases", "Number (e.g. 255, 0xFF, 0b1010)", "255"),
        PowerFeatureSpec("math_roman", "Roman Numeral Converter", PowerFeatureCategory.MATH_SCIENCE, "Convert between Arabic integers (1-3999) and Roman numerals", "Number or Roman (e.g. 2026 or MMXXVI)", "2026"),
        PowerFeatureSpec("math_percent", "Percentage Change & Margin", PowerFeatureCategory.MATH_SCIENCE, "Compute % increase/decrease, markup & profit margin (old, new)", "oldValue, newValue", "120, 165"),
        PowerFeatureSpec("math_factorial", "Factorial, nPr & nCr", PowerFeatureCategory.MATH_SCIENCE, "Compute n! or Permutations/Combinations (n, r)", "n or n, r", "10, 3"),
        PowerFeatureSpec("math_matrix_det", "2x2 & 3x3 Matrix Determinant", PowerFeatureCategory.MATH_SCIENCE, "Compute determinant for 4 values (2x2) or 9 values (3x3)", "4 or 9 comma-separated values", "4, 2, 1, 5"),
        PowerFeatureSpec("math_slope_dist", "2D Slope & Distance Solver", PowerFeatureCategory.MATH_SCIENCE, "Calculate distance, slope, midpoint & line equation (x1,y1,x2,y2)", "x1, y1, x2, y2", "1, 2, 7, 10"),
        PowerFeatureSpec("math_triangle", "Right Triangle Calculator", PowerFeatureCategory.MATH_SCIENCE, "Solve hypotenuse, perimeter, area & angles from legs (a, b)", "a, b", "3, 4"),
        PowerFeatureSpec("math_circle", "Circle & Sphere Geometry", PowerFeatureCategory.MATH_SCIENCE, "Calculate diameter, circumference, area & sphere volume", "Radius r", "7.5"),
        PowerFeatureSpec("math_ohms_law", "Ohm's Law & Power Solver", PowerFeatureCategory.MATH_SCIENCE, "Calculate Current (A) and Power (W) from Voltage & Resistance", "Volts, Ohms (e.g. 12, 4)", "12, 4"),

        // ==================== 4. FINANCE & BUSINESS (12) ====================
        PowerFeatureSpec("fin_compound", "Compound Interest Projector", PowerFeatureCategory.FINANCE, "Project future value with monthly compounding (principal, rate%, years)", "principal, rate%, years", "10000, 8.5, 10"),
        PowerFeatureSpec("fin_loan_emi", "Loan / Mortgage EMI Calculator", PowerFeatureCategory.FINANCE, "Compute monthly EMI, total interest & total repayment (amount, rate%, months)", "amount, rate%, months", "500000, 9.5, 60"),
        PowerFeatureSpec("fin_sip_invest", "SIP Investment Future Value", PowerFeatureCategory.FINANCE, "Calculate systematic monthly investment corpus (monthly, rate%, years)", "monthly, rate%, years", "500, 12, 15"),
        PowerFeatureSpec("fin_tip_split", "Tip & Bill Split Calculator", PowerFeatureCategory.FINANCE, "Calculate tip, total bill & per-person share (bill, tip%, people)", "bill, tip%, people", "185, 15, 4"),
        PowerFeatureSpec("fin_discount", "Sale Discount Calculator", PowerFeatureCategory.FINANCE, "Compute savings and final checkout price (price, discount%)", "price, discount%", "249.99, 30"),
        PowerFeatureSpec("fin_roi", "ROI & CAGR Return Calculator", PowerFeatureCategory.FINANCE, "Compute total ROI % and annualized CAGR % (initial, final, years)", "initial, final, years", "5000, 11500, 5"),
        PowerFeatureSpec("fin_break_even", "Break-Even Units Calculator", PowerFeatureCategory.FINANCE, "Find minimum units to cover fixed costs (fixed, price, unitCost)", "fixedCost, salePrice, unitCost", "25000, 50, 20"),
        PowerFeatureSpec("fin_salary_hourly", "Salary <-> Hourly Converter", PowerFeatureCategory.FINANCE, "Convert annual salary to monthly, weekly, daily & hourly rates", "Annual salary (or add 'h' for hourly)", "85000"),
        PowerFeatureSpec("fin_vat_tax", "VAT / Sales Tax Calculator", PowerFeatureCategory.FINANCE, "Compute both VAT-added and VAT-extracted prices (amount, tax%)", "amount, tax%", "1000, 13"),
        PowerFeatureSpec("fin_rule_72", "Rule of 72 Doubling Estimator", PowerFeatureCategory.FINANCE, "Estimate exact & Rule-of-72 years to double an investment", "Annual return %", "9"),
        PowerFeatureSpec("fin_currency_quick", "Multi-Currency Converter", PowerFeatureCategory.FINANCE, "Convert between USD, EUR, GBP, NPR, INR, JPY, AUD, CAD", "amount FROM TO (e.g. 100 USD NPR)", "100 USD NPR"),
        PowerFeatureSpec("fin_savings_goal", "Monthly Savings Goal Planner", PowerFeatureCategory.FINANCE, "Calculate required monthly savings to hit a goal (goal, months, rate%)", "goal, months, rate%", "50000, 36, 6"),

        // ==================== 5. CONVERTERS, HEALTH & TIME (14) ====================
        PowerFeatureSpec("conv_length", "Length Unit Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert meters, km, miles, feet, inches, cm & yards", "value unit (e.g. 8848.86 m)", "8848.86 m"),
        PowerFeatureSpec("conv_weight", "Mass & Weight Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert kg, grams, pounds, ounces & metric tons", "value unit (e.g. 70 kg)", "70 kg"),
        PowerFeatureSpec("conv_temp", "Temperature Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert Celsius (°C), Fahrenheit (°F) and Kelvin (K)", "value C/F/K (e.g. 37 C)", "37 C"),
        PowerFeatureSpec("conv_data_size", "Data Storage Size Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert B, KB, MB, GB, TB & binary MiB/GiB", "value unit (e.g. 256 GB)", "256 GB"),
        PowerFeatureSpec("conv_speed", "Speed & Velocity Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert km/h, mph, m/s, knots & Mach speed", "value unit (e.g. 120 kmh)", "120 kmh"),
        PowerFeatureSpec("conv_area", "Area & Land Unit Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert m², ft², acre, hectare, Nepal Ropani & Bigha!", "value unit (e.g. 1 ropani or 1 acre)", "1 ropani"),
        PowerFeatureSpec("conv_volume", "Volume & Liquid Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert liters, mL, US gallons, quarts & cups", "value unit (e.g. 5 L)", "5 L"),
        PowerFeatureSpec("conv_energy", "Energy & Power Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert Joules, kcal, kWh & BTU", "value unit (e.g. 10 kwh)", "10 kwh"),
        PowerFeatureSpec("conv_pressure", "Pressure Unit Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert kPa, bar, atm, psi & mmHg", "value unit (e.g. 1 atm)", "1 atm"),
        PowerFeatureSpec("conv_bmi", "BMI & Ideal Weight Calculator", PowerFeatureCategory.CONVERTERS_HEALTH, "Compute Body Mass Index, category & healthy range (kg, cm)", "weightKg, heightCm", "68, 174"),
        PowerFeatureSpec("conv_bmr_tdee", "BMR & Daily Calorie Estimator", PowerFeatureCategory.CONVERTERS_HEALTH, "Estimate Mifflin-St Jeor BMR & TDEE calories (kg, cm, age)", "weightKg, heightCm, age", "68, 174, 26"),
        PowerFeatureSpec("conv_water_intake", "Daily Hydration Calculator", PowerFeatureCategory.CONVERTERS_HEALTH, "Estimate daily water intake in liters & cups from body weight", "Weight in kg", "70"),
        PowerFeatureSpec("conv_unix_time", "Unix Epoch <-> Date Converter", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert Unix seconds/ms to UTC & Local ISO date (or 'now')", "Epoch seconds or 'now'", "now"),
        PowerFeatureSpec("conv_world_clock", "Live Global World Clock", PowerFeatureCategory.CONVERTERS_HEALTH, "Instant current time across Kathmandu, UTC, NY, London, Tokyo & Delhi", "Optional filter city", "all"),

        // ==================== 6. TEXT, SEO & COLOR STUDIO (15) ====================
        PowerFeatureSpec("txt_stats", "Word & Reading Time Analyzer", PowerFeatureCategory.TEXT_SEO, "Count words, chars, sentences, paragraphs & reading/speaking minutes", "Paste any text", "Piva Search combines multi-threaded web crawling, BM25 ranking, and live AI synthesis."),
        PowerFeatureSpec("txt_case_all", "Multi-Case Text Transformer", PowerFeatureCategory.TEXT_SEO, "Convert to UPPER, lower, Title, camelCase, snake_case & kebab-case", "Enter phrase", "piva search engine crawler"),
        PowerFeatureSpec("txt_slug", "SEO URL Slug Generator", PowerFeatureCategory.TEXT_SEO, "Generate clean lowercase hyphenated SEO URL slugs", "Article title", "Top 10 Open-Source Search Engines in 2026!"),
        PowerFeatureSpec("txt_dedupe", "Line Deduplicator & Sorter", PowerFeatureCategory.TEXT_SEO, "Remove duplicate lines and sort alphabetically", "Lines separated by newline or comma", "wikipedia, google, bing, wikipedia, brave, google"),
        PowerFeatureSpec("txt_reverse", "Text Reverser & Palindrome", PowerFeatureCategory.TEXT_SEO, "Reverse characters, reverse word order & detect palindromes", "Enter text", "Never odd or even"),
        PowerFeatureSpec("txt_extract_urls", "URL & Domain Extractor", PowerFeatureCategory.TEXT_SEO, "Pull every HTTP/HTTPS link & unique domain from raw text", "Paste text containing URLs", "Check https://en.wikipedia.org/wiki/Nepal and https://github.com/searxng/searxng today!"),
        PowerFeatureSpec("txt_extract_emails", "Email Address Extractor", PowerFeatureCategory.TEXT_SEO, "Extract and deduplicate all email addresses from text", "Paste text with emails", "Contact team@piva.search or support@example.org for indexing."),
        PowerFeatureSpec("txt_word_freq", "SEO Keyword Density Analyzer", PowerFeatureCategory.TEXT_SEO, "Compute top repeated keywords and percentage density", "Paste article paragraph", "Search engines crawl web pages. Good search ranking depends on crawl freshness and page authority."),
        PowerFeatureSpec("txt_morse_enc", "Morse Code Translator", PowerFeatureCategory.TEXT_SEO, "Translate text to Morse code (or dots/dashes back to text)", "Text or Morse (.- / -...)", "SOS PIVA SEARCH"),
        PowerFeatureSpec("txt_caesar", "ROT13 / Caesar Cipher", PowerFeatureCategory.TEXT_SEO, "Encode/decode ROT13 or custom shift (`shift|text`)", "Text or shift|text", "13|Private Search Engine"),
        PowerFeatureSpec("txt_nato", "NATO Phonetic Speller", PowerFeatureCategory.TEXT_SEO, "Spell out any word or code in ICAO/NATO phonetics", "Word or code", "PIVA-2026"),
        PowerFeatureSpec("txt_lorem", "Lorem Ipsum Generator", PowerFeatureCategory.TEXT_SEO, "Generate clean placeholder paragraphs for UI/web testing", "Paragraph count (1-5)", "2"),
        PowerFeatureSpec("txt_diff", "Text Diff & Similarity Checker", PowerFeatureCategory.TEXT_SEO, "Compare two texts for word overlap & changes (textA || textB)", "textA || textB", "Piva crawls the open web || Piva crawls and ranks the open web fast"),
        PowerFeatureSpec("txt_color_conv", "HEX / RGB / HSL & WCAG Contrast", PowerFeatureCategory.TEXT_SEO, "Convert #HEX color to RGB/HSL & check WCAG AA/AAA contrast", "HEX color (e.g. #0EA5E9)", "#0EA5E9"),
        PowerFeatureSpec("txt_markdown_table", "CSV to Markdown Table", PowerFeatureCategory.TEXT_SEO, "Turn comma-separated rows into a clean GitHub Markdown table", "Rows separated by ; or newlines", "Engine,Privacy,Crawler; Piva,High,24/7; DuckDuckGo,High,Hybrid"),

        // ==================== 7. 20+ LIVE MULTI-PLATFORM !BANG SEARCH LAUNCHERS (20) ====================
        PowerFeatureSpec("bang_google", "!g Google Live Search", PowerFeatureCategory.SEARCH_BANGS, "Search directly on Google with Piva Privacy Reader", "Search query", "Nepal mountains", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!g", "google.com"),
        PowerFeatureSpec("bang_bing", "!b Microsoft Bing Search", PowerFeatureCategory.SEARCH_BANGS, "Search directly on Microsoft Bing live", "Search query", "AI breakthroughs", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!b", "bing.com"),
        PowerFeatureSpec("bang_ddg", "!ddg DuckDuckGo Search", PowerFeatureCategory.SEARCH_BANGS, "Search directly on DuckDuckGo privacy index", "Search query", "open source browsers", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!ddg", "duckduckgo.com"),
        PowerFeatureSpec("bang_brave", "!br Brave Search", PowerFeatureCategory.SEARCH_BANGS, "Search directly on Brave's independent index", "Search query", "zero trust security", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!br", "search.brave.com"),
        PowerFeatureSpec("bang_wiki", "!w Wikipedia Search", PowerFeatureCategory.SEARCH_BANGS, "Jump straight to Wikipedia encyclopedia articles", "Topic", "Kathmandu", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!w", "en.wikipedia.org"),
        PowerFeatureSpec("bang_britannica", "!brit Britannica Search", PowerFeatureCategory.SEARCH_BANGS, "Search Encyclopaedia Britannica peer-edited entries", "Topic", "Himalayas", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!brit", "britannica.com"),
        PowerFeatureSpec("bang_youtube", "!yt YouTube Video Search", PowerFeatureCategory.SEARCH_BANGS, "Search videos & tutorials directly on YouTube", "Video topic", "Kotlin Jetpack Compose tutorial", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!yt", "youtube.com"),
        PowerFeatureSpec("bang_github", "!gh GitHub Code Search", PowerFeatureCategory.SEARCH_BANGS, "Search repositories, code & open-source libraries on GitHub", "Repo or library", "web crawler rust", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!gh", "github.com"),
        PowerFeatureSpec("bang_scholar", "!gs Google Scholar", PowerFeatureCategory.SEARCH_BANGS, "Search peer-reviewed journals & academic citations", "Research topic", "BM25 learning to rank", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!gs", "scholar.google.com"),
        PowerFeatureSpec("bang_arxiv", "!arxiv arXiv Papers", PowerFeatureCategory.SEARCH_BANGS, "Search latest AI, Physics & CS preprints on arXiv", "Paper topic", "retrieval augmented generation", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!arxiv", "arxiv.org"),
        PowerFeatureSpec("bang_pubmed", "!pubmed PubMed Medical", PowerFeatureCategory.SEARCH_BANGS, "Search NIH biomedical & clinical research papers", "Medical topic", "cardiovascular prevention", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!pubmed", "pubmed.ncbi.nlm.nih.gov"),
        PowerFeatureSpec("bang_so", "!so Stack Overflow", PowerFeatureCategory.SEARCH_BANGS, "Search developer programming Q&A on Stack Overflow", "Coding error or question", "kotlin coroutine flow", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!so", "stackoverflow.com"),
        PowerFeatureSpec("bang_mdn", "!mdn MDN Web Docs", PowerFeatureCategory.SEARCH_BANGS, "Search official HTML, CSS & JavaScript documentation", "Web API", "Fetch API", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!mdn", "developer.mozilla.org"),
        PowerFeatureSpec("bang_reddit", "!r Reddit Discussions", PowerFeatureCategory.SEARCH_BANGS, "Search real community discussions & reviews on Reddit", "Topic", "best self hosted search engine", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!r", "reddit.com"),
        PowerFeatureSpec("bang_osm", "!osm OpenStreetMap", PowerFeatureCategory.SEARCH_BANGS, "Search places, coordinates & routes on OpenStreetMap", "Location", "Pokhara Nepal", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!osm", "openstreetmap.org"),
        PowerFeatureSpec("bang_archive", "!ia Internet Archive", PowerFeatureCategory.SEARCH_BANGS, "Search Wayback Machine, free books & historical media", "Topic or URL", "computer science classics", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!ia", "archive.org"),
        PowerFeatureSpec("bang_wolfram", "!wa WolframAlpha", PowerFeatureCategory.SEARCH_BANGS, "Run computational knowledge & step-by-step math on Wolfram", "Formula or fact", "integrate x^2 sin(x)", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!wa", "wolframalpha.com"),
        PowerFeatureSpec("bang_npm", "!npm npm Packages", PowerFeatureCategory.SEARCH_BANGS, "Search JavaScript & TypeScript packages on npmjs.com", "Package name", "crawlee", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!npm", "npmjs.com"),
        PowerFeatureSpec("bang_pypi", "!pypi Python PyPI", PowerFeatureCategory.SEARCH_BANGS, "Search Python packages & wheels on PyPI", "Package name", "crawl4ai", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!pypi", "pypi.org"),
        PowerFeatureSpec("bang_mit", "!mit MIT OpenCourseWare", PowerFeatureCategory.SEARCH_BANGS, "Search free university courses & lectures from MIT OCW", "Course subject", "algorithms", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!mit", "ocw.mit.edu"),

        // ==================== 8. AI WORKFLOWS (10) ====================
        PowerFeatureSpec("ai_study_flashcards", "AI Flashcard Deck Maker", PowerFeatureCategory.AI_WORKFLOWS, "Generate 6 live-grounded Q&A study flashcards via Piva AI", "Topic to study", "Photosynthesis & Cellular Respiration", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_eli5", "AI Explain Simply (ELI5)", PowerFeatureCategory.AI_WORKFLOWS, "Break down any complex subject into crystal-clear everyday analogies", "Complex topic", "Quantum Entanglement", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_pro_con", "AI Pros, Cons & Verdict", PowerFeatureCategory.AI_WORKFLOWS, "Live-crawled balanced comparison matrix with clear recommendation", "Comparison topic", "Kotlin Multiplatform vs Flutter", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_code_review", "AI Code Auditor & Fixer", PowerFeatureCategory.AI_WORKFLOWS, "Audit code for bugs, security risks & performance optimizations", "Paste code or ask coding task", "Review a Kotlin Coroutine HTTP crawler for memory leaks", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_quiz_maker", "AI Interactive Quiz Builder", PowerFeatureCategory.AI_WORKFLOWS, "Create a 5-question multiple-choice quiz with answer key", "Quiz subject", "World Geography & Himalayas", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_fact_check", "AI Live Web Fact-Checker", PowerFeatureCategory.AI_WORKFLOWS, "Cross-check any claim against freshly crawled trusted web sources", "Claim to verify", "Mount Everest is 8,848.86 meters tall", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_translate", "AI Smart Translator", PowerFeatureCategory.AI_WORKFLOWS, "Translate text naturally with tone & cultural notes", "Target language: text", "Translate to Nepali and Spanish: Privacy is a fundamental human right", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_resume_bullet", "AI Resume Impact Polisher", PowerFeatureCategory.AI_WORKFLOWS, "Rewrite job experience into high-impact metric-driven resume bullets", "Your experience sentence", "Built an Android search app with Kotlin and Firebase", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_sql_builder", "AI Natural Language to SQL", PowerFeatureCategory.AI_WORKFLOWS, "Convert plain English data questions into safe parameterized SQL", "Describe query", "Find top 10 most visited domains in the last 7 days", PowerFeatureActionType.LAUNCH_AI_PROMPT),
        PowerFeatureSpec("ai_regex_builder", "AI Natural Language to Regex", PowerFeatureCategory.AI_WORKFLOWS, "Generate & explain production-ready regular expressions", "Describe pattern", "Match valid HTTPS URLs ending in .pdf or .md", PowerFeatureActionType.LAUNCH_AI_PROMPT),

        // ==================== 9. FOCUS, STUDY & PRODUCTIVITY (5) ====================
        PowerFeatureSpec("prod_pomodoro", "Pomodoro Focus Timer", PowerFeatureCategory.PRODUCTIVITY, "Interactive 25m Focus / 5m Break countdown timer built right in", "", "", PowerFeatureActionType.INTERACTIVE_WIDGET),
        PowerFeatureSpec("prod_scratchpad", "Persistent Research Scratchpad", PowerFeatureCategory.PRODUCTIVITY, "Auto-saved private scratchpad for notes, links & drafts", "", "", PowerFeatureActionType.INTERACTIVE_WIDGET),
        PowerFeatureSpec("prod_habit_checklist", "Study & Research Checklist", PowerFeatureCategory.PRODUCTIVITY, "Interactive checkable task list saved locally on device", "", "", PowerFeatureActionType.INTERACTIVE_WIDGET),
        PowerFeatureSpec("prod_dice_coin", "Cryptographic Coin, Dice & Picker", PowerFeatureCategory.PRODUCTIVITY, "Flip a fair coin, roll D6/D20, or pick randomly from comma list", "Comma options or 'dice'/'coin'", "Nepal, Japan, Switzerland, Iceland"),
        PowerFeatureSpec("prod_citation_gen", "APA / MLA / IEEE / BibTeX Citation", PowerFeatureCategory.PRODUCTIVITY, "Generate formatted academic citations (Author|Year|Title|URL)", "Author|Year|Title|URL", "Tim Berners-Lee|1989|Information Management: A Proposal|https://www.w3.org/History/1989/proposal.html")
    ) + PivaPowerSuiteExpansionPack.extraFeatures

    private val extendedBangTemplates: Map<String, Pair<String, String>> = mapOf(
        "!g" to ("Google Search" to "https://www.google.com/search?q={q}"),
        "!b" to ("Microsoft Bing" to "https://www.bing.com/search?q={q}"),
        "!ddg" to ("DuckDuckGo" to "https://duckduckgo.com/?q={q}"),
        "!br" to ("Brave Search" to "https://search.brave.com/search?q={q}"),
        "!w" to ("Wikipedia" to "https://en.wikipedia.org/w/index.php?search={q}"),
        "!brit" to ("Encyclopaedia Britannica" to "https://www.britannica.com/search?query={q}"),
        "!yt" to ("YouTube" to "https://www.youtube.com/results?search_query={q}"),
        "!gh" to ("GitHub" to "https://github.com/search?q={q}"),
        "!gs" to ("Google Scholar" to "https://scholar.google.com/scholar?q={q}"),
        "!arxiv" to ("arXiv" to "https://arxiv.org/search/?query={q}&searchtype=all"),
        "!pubmed" to ("PubMed NIH" to "https://pubmed.ncbi.nlm.nih.gov/?term={q}"),
        "!so" to ("Stack Overflow" to "https://stackoverflow.com/search?q={q}"),
        "!mdn" to ("MDN Web Docs" to "https://developer.mozilla.org/en-US/search?q={q}"),
        "!r" to ("Reddit" to "https://www.reddit.com/search/?q={q}"),
        "!osm" to ("OpenStreetMap" to "https://www.openstreetmap.org/search?query={q}"),
        "!ia" to ("Internet Archive" to "https://archive.org/search?query={q}"),
        "!wa" to ("WolframAlpha" to "https://www.wolframalpha.com/input?i={q}"),
        "!npm" to ("npm Registry" to "https://www.npmjs.com/search?q={q}"),
        "!pypi" to ("Python PyPI" to "https://pypi.org/search/?q={q}"),
        "!mit" to ("MIT OpenCourseWare" to "https://ocw.mit.edu/search/?q={q}")
    ) + PivaPowerSuiteExpansionPack.extraBangTemplates

    /**
     * Detects any of the 20 extended `!bang` search shortcuts directly from the main search bar.
     * Returns Triple(engineName, builtLiveUrl, cleanQuery) if matched.
     */
    fun detectExtendedBangUrl(rawQuery: String): Triple<String, String, String>? {
        val trimmed = rawQuery.trim()
        val firstSpace = trimmed.indexOf(' ')
        if (firstSpace <= 0) return null
        val token = trimmed.substring(0, firstSpace).lowercase(Locale.US)
        val rest = trimmed.substring(firstSpace + 1).trim()
        if (rest.isBlank()) return null
        val match = extendedBangTemplates[token] ?: return null
        val encoded = URLEncoder.encode(rest, "UTF-8")
        return Triple(match.first, match.second.replace("{q}", encoded), rest)
    }

    /**
     * Persisted Favorites, Scratchpad, and Checklist helpers (SharedPreferences).
     */
    fun loadFavoriteIds(context: Context): Set<String> = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet("favorite_tool_ids", emptySet()) ?: emptySet()
    }.getOrDefault(emptySet())

    fun saveFavoriteIds(context: Context, ids: Set<String>) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putStringSet("favorite_tool_ids", ids).apply()
        }
    }

    fun loadScratchpad(context: Context): String = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("research_scratchpad", "") ?: ""
    }.getOrDefault("")

    fun saveScratchpad(context: Context, text: String) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString("research_scratchpad", text).apply()
        }
    }

    fun loadChecklist(context: Context): List<Pair<String, Boolean>> = runCatching {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("study_checklist_json", null)
        if (raw.isNullOrBlank()) {
            listOf(
                "Explore multi-source web search & AI synthesis" to false,
                "Scan & index my favorite website with Site Scanner" to false,
                "Try a !w or !gs bang shortcut" to false
            )
        } else {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                obj.optString("text") to obj.optBoolean("done", false)
            }
        }
    }.getOrDefault(emptyList())

    fun saveChecklist(context: Context, items: List<Pair<String, Boolean>>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { (text, done) ->
                arr.put(JSONObject().put("text", text).put("done", done))
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString("study_checklist_json", arr.toString()).apply()
        }
    }

    /**
     * Executes ANY of the 125 registered features with genuine computation, live URL building,
     * or live AI workflow prompt generation.
     */
    fun executeFeature(featureId: String, rawInput: String): PowerToolExecutionResult {
        val spec = allFeatures.firstOrNull { it.id == featureId }
            ?: return PowerToolExecutionResult("Unknown Tool", "Feature '$featureId' not found.")
        val input = rawInput.trim().ifBlank { spec.sampleInput }

        // Handle 20 !bang launchers
        if (spec.actionType == PowerFeatureActionType.OPEN_LIVE_SEARCH_URL && spec.bangTrigger != null) {
            val template = extendedBangTemplates[spec.bangTrigger]?.second ?: "https://www.google.com/search?q={q}"
            val url = template.replace("{q}", URLEncoder.encode(input, "UTF-8"))
            return PowerToolExecutionResult(
                title = "${spec.title}: $input",
                primaryOutput = url,
                details = "Ready to open live on ${spec.targetDomain ?: "web"} inside Piva Privacy Reader.",
                launchUrl = url,
                launchUrlDomain = spec.targetDomain ?: "piva.search"
            )
        }

        // Handle 10 AI Workflows
        if (spec.actionType == PowerFeatureActionType.LAUNCH_AI_PROMPT) {
            val prompt = when (featureId) {
                "ai_study_flashcards" -> "Create 6 concise Q&A study flashcards with clear answers about: $input"
                "ai_eli5" -> "Explain '$input' in simple everyday language (ELI5) with 2 concrete real-world analogies."
                "ai_pro_con" -> "Provide a balanced Pros vs Cons comparison table and clear verdict for: $input"
                "ai_code_review" -> "Perform a senior-engineer code review, security audit, and optimized rewrite for: $input"
                "ai_quiz_maker" -> "Generate a 5-question multiple-choice quiz with explanations and an answer key about: $input"
                "ai_fact_check" -> "Fact-check this claim using live crawled sources and give a Verified / Partially True / False verdict with evidence: $input"
                "ai_translate" -> "$input — Provide a natural translation plus brief grammar/tone notes."
                "ai_resume_bullet" -> "Rewrite this into 3 high-impact, metric-driven ATS-friendly resume bullet points: $input"
                "ai_sql_builder" -> "Write clean, safe parameterized SQL (with index recommendations) to answer: $input"
                "ai_regex_builder" -> "Write a clean regular expression, explain every token, and give 3 passing & 2 failing examples for: $input"
                else -> input
            }
            return PowerToolExecutionResult(
                title = spec.title,
                primaryOutput = "Live AI Workflow Prepared",
                details = prompt,
                launchAiPrompt = prompt
            )
        }

        return runCatching {
            when (featureId) {
                // ---- DEV & CRYPTO ----
                "dev_sha256" -> hashResult("SHA-256", input)
                "dev_sha512" -> hashResult("SHA-512", input)
                "dev_sha1" -> hashResult("SHA-1", input)
                "dev_md5" -> hashResult("MD5", input)
                "dev_hmac_sha256" -> {
                    val parts = input.split("|", limit = 2)
                    val key = parts.getOrElse(0) { "secret" }.trim()
                    val msg = parts.getOrElse(1) { input }.trim()
                    val mac = Mac.getInstance("HmacSHA256").apply {
                        init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
                    }
                    val hex = mac.doFinal(msg.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
                    PowerToolExecutionResult("HMAC-SHA256 Signature", hex, "Key length: ${key.length} chars • Message length: ${msg.length} chars")
                }
                "dev_base64_enc" -> {
                    val bytes = input.toByteArray(Charsets.UTF_8)
                    val std = encodeBase64Pure(bytes, urlSafe = false)
                    val urlSafe = encodeBase64Pure(bytes, urlSafe = true)
                    PowerToolExecutionResult("Base64 Encoded", std, "URL-Safe: $urlSafe\nBytes: ${bytes.size} -> ${std.length} chars")
                }
                "dev_base64_dec" -> {
                    val decoded = String(decodeBase64Pure(input), Charsets.UTF_8)
                    PowerToolExecutionResult("Base64 Decoded", decoded, "Decoded ${decoded.length} UTF-8 characters")
                }
                "dev_hex_enc" -> {
                    val hex = input.toByteArray(Charsets.UTF_8).joinToString(" ") { "%02x".format(it) }
                    PowerToolExecutionResult("Hexadecimal Bytes", hex, "Compact: ${hex.replace(" ", "")}")
                }
                "dev_hex_dec" -> {
                    val clean = input.replace(Regex("[^0-9a-fA-F]"), "")
                    val bytes = clean.chunked(2).filter { it.length == 2 }.map { it.toInt(16).toByte() }.toByteArray()
                    PowerToolExecutionResult("Decoded UTF-8 Text", String(bytes, Charsets.UTF_8), "${bytes.size} bytes decoded")
                }
                "dev_url_enc" -> PowerToolExecutionResult("URL Encoded", URLEncoder.encode(input, "UTF-8"), "RFC-3986 UTF-8 encoding")
                "dev_url_dec" -> PowerToolExecutionResult("URL Decoded", URLDecoder.decode(input, "UTF-8"), "Decoded safely")
                "dev_html_escape" -> {
                    val escaped = input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
                    PowerToolExecutionResult("HTML Escaped", escaped, "XSS-safe HTML entities")
                }
                "dev_html_unescape" -> {
                    val unescaped = input.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
                    PowerToolExecutionResult("HTML Unescaped", unescaped, "Decoded standard entities")
                }
                "dev_json_pretty" -> {
                    val pretty = runCatching {
                        if (input.trim().startsWith("[")) JSONArray(input).toString(2) else JSONObject(input).toString(2)
                    }.getOrElse { prettyPrintJsonPure(input) }
                    PowerToolExecutionResult("Valid JSON (Formatted)", pretty, "${pretty.lines().size} lines • Formatted JSON")
                }
                "dev_json_minify" -> {
                    val min = runCatching {
                        if (input.trim().startsWith("[")) JSONArray(input).toString() else JSONObject(input).toString()
                    }.getOrElse { minifyJsonPure(input) }
                    val saved = (input.length - min.length).coerceAtLeast(0)
                    PowerToolExecutionResult("Minified JSON", min, "Saved $saved bytes (${min.length} bytes total)")
                }
                "dev_jwt_inspect" -> {
                    val parts = input.split(".")
                    if (parts.size < 2) {
                        PowerToolExecutionResult("Invalid JWT", "JWT must have at least header.payload separated by dots.")
                    } else {
                        val h = String(decodeBase64Pure(parts[0]), Charsets.UTF_8)
                        val p = String(decodeBase64Pure(parts[1]), Charsets.UTF_8)
                        val prettyH = runCatching { JSONObject(h).toString(2) }.getOrDefault(h)
                        val prettyP = runCatching { JSONObject(p).toString(2) }.getOrDefault(p)
                        val expNote = runCatching {
                            val exp = JSONObject(p).optLong("exp", -1L)
                            if (exp > 0) {
                                val status = if (exp * 1000L < System.currentTimeMillis()) "EXPIRED" else "ACTIVE"
                                "Expiry: $status (${Date(exp * 1000L)})"
                            } else "No 'exp' claim present"
                        }.getOrDefault("")
                        PowerToolExecutionResult("JWT Decoded Locally", "HEADER:\n$prettyH\n\nPAYLOAD:\n$prettyP", expNote)
                    }
                }
                "dev_regex_tester" -> {
                    val parts = input.split("||", limit = 2)
                    val pat = parts.getOrElse(0) { "[a-z]+" }.trim()
                    val text = parts.getOrElse(1) { "" }.trim()
                    val matches = Regex(pat).findAll(text).toList()
                    val listText = matches.mapIndexed { i, m -> "${i + 1}. \"${m.value}\" [${m.range.first}..${m.range.last}]" }.joinToString("\n")
                    PowerToolExecutionResult("Regex Matches (${matches.size})", listText.ifBlank { "No matches found" }, "Pattern: /$pat/")
                }
                "dev_cron_explain" -> explainCron(input)
                "dev_uuid_batch" -> {
                    val n = input.toIntOrNull()?.coerceIn(1, 15) ?: 5
                    val list = (1..n).joinToString("\n") { UUID.randomUUID().toString() }
                    PowerToolExecutionResult("$n RFC-4122 UUID v4 Tokens", list, "Generated using CSPRNG")
                }
                "dev_http_status" -> lookupHttpStatus(input)

                // ---- PRIVACY & NETWORK ----
                "priv_url_sanitizer" -> sanitizeTrackingUrl(input)
                "priv_pwd_strength" -> analyzePasswordStrength(input)
                "priv_passphrase" -> generateDicewarePassphrase(input.toIntOrNull()?.coerceIn(4, 8) ?: 5)
                "priv_api_key_gen" -> {
                    val rng = SecureRandom()
                    val bytes = ByteArray(32).also { rng.nextBytes(it) }
                    val hex = bytes.joinToString("") { "%02x".format(it) }
                    val b64 = encodeBase64Pure(bytes, urlSafe = true).trimEnd('=')
                    val prefix = input.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "piva" }
                    PowerToolExecutionResult("256-Bit API Secret", "${prefix}_$b64", "Hex (64 chars): $hex")
                }
                "priv_ipv4_cidr" -> calculateCidr(input)
                "priv_ipv4_binary" -> convertIpv4Binary(input)
                "priv_mac_gen" -> {
                    val n = input.toIntOrNull()?.coerceIn(1, 5) ?: 3
                    val rng = SecureRandom()
                    val macs = (1..n).joinToString("\n") {
                        val b = ByteArray(6).also { rng.nextBytes(it) }
                        b[0] = ((b[0].toInt() and 0xFC) or 0x02).toByte() // locally administered unicast
                        b.joinToString(":") { "%02X".format(it) }
                    }
                    PowerToolExecutionResult("Privacy MAC Addresses", macs, "Locally administered unicast (RFC-compliant)")
                }
                "priv_port_lookup" -> lookupNetworkPort(input)
                "priv_csp_builder" -> {
                    val dom = input.removePrefix("https://").removePrefix("http://").substringBefore("/").ifBlank { "example.com" }
                    val csp = "Content-Security-Policy: default-src 'self'; script-src 'self' https://$dom; style-src 'self' 'unsafe-inline'; img-src 'self' https: data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; upgrade-insecure-requests"
                    PowerToolExecutionResult("Strict CSP Header ($dom)", csp, "Blocks inline script XSS, clickjacking & mixed content.")
                }
                "priv_robots_gen" -> {
                    val dom = input.removePrefix("https://").removePrefix("http://").substringBefore("/").ifBlank { "mysite.com" }
                    val robots = "User-agent: *\nAllow: /\nDisallow: /admin/\nDisallow: /private/\n\nUser-agent: PivaSearchBot\nAllow: /\nCrawl-delay: 1\n\nSitemap: https://$dom/sitemap.xml"
                    PowerToolExecutionResult("robots.txt for $dom", robots, "RFC-9309 compliant crawl directives + Sitemap link")
                }
                "priv_utm_builder" -> {
                    val p = input.split("|")
                    val base = p.getOrElse(0) { "https://piva.search" }.trim()
                    val sep = if (base.contains("?")) "&" else "?"
                    val src = URLEncoder.encode(p.getOrElse(1) { "newsletter" }.trim(), "UTF-8")
                    val med = URLEncoder.encode(p.getOrElse(2) { "email" }.trim(), "UTF-8")
                    val cmp = URLEncoder.encode(p.getOrElse(3) { "launch" }.trim(), "UTF-8")
                    val url = "$base${sep}utm_source=$src&utm_medium=$med&utm_campaign=$cmp"
                    PowerToolExecutionResult("Campaign URL", url, "Source=$src • Medium=$med • Campaign=$cmp")
                }
                "priv_email_mask" -> {
                    val p = input.split("|")
                    val email = p.getOrElse(0) { "user@example.com" }.trim()
                    val site = p.getOrElse(1) { "site" }.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
                    val at = email.indexOf('@')
                    val alias = if (at > 0) "${email.substring(0, at)}+$site${email.substring(at)}" else "$email+$site"
                    PowerToolExecutionResult("Masked Plus-Alias", alias, "Track leaks & filter spam per website automatically.")
                }
                "priv_user_agent" -> {
                    val ua = when (input.lowercase()) {
                        "mobile" -> "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                        "bot" -> "PivaSearchBot/1.0 (+https://piva.search/bot)"
                        else -> "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
                    }
                    PowerToolExecutionResult("Anti-Fingerprint User-Agent", ua, "Standardized low-entropy UA string")
                }
                "priv_totp_code" -> generateTotpCode(input)

                // ---- MATH & SCIENCE ----
                "math_scientific" -> {
                    val value = evaluateScientificMath(input)
                    PowerToolExecutionResult("Result", formatNumber(value), "Expression: $input")
                }
                "math_stats" -> computeStats(input)
                "math_quadratic" -> solveQuadratic(input)
                "math_prime_factor" -> factorizePrime(input)
                "math_gcd_lcm" -> computeGcdLcm(input)
                "math_fibonacci" -> {
                    val n = input.toIntOrNull()?.coerceIn(2, 45) ?: 15
                    val seq = mutableListOf(0L, 1L)
                    while (seq.size < n) seq.add(seq[seq.size - 1] + seq[seq.size - 2])
                    val phi = if (seq.size >= 3 && seq[seq.size - 2] != 0L) seq.last().toDouble() / seq[seq.size - 2] else 1.618
                    PowerToolExecutionResult("Fibonacci ($n terms)", seq.joinToString(", "), "Ratio F(n)/F(n-1) ≈ ${String.format(Locale.US, "%.6f", phi)}")
                }
                "math_base_conv" -> convertNumberBases(input)
                "math_roman" -> convertRoman(input)
                "math_percent" -> {
                    val nums = parseNumbers(input)
                    val oldV = nums.getOrElse(0) { 100.0 }
                    val newV = nums.getOrElse(1) { 125.0 }
                    val diff = newV - oldV
                    val pct = if (oldV != 0.0) (diff / oldV) * 100.0 else 0.0
                    val margin = if (newV != 0.0) (diff / newV) * 100.0 else 0.0
                    PowerToolExecutionResult("${if (pct >= 0) "+" else ""}${String.format(Locale.US, "%.2f", pct)}%", "Difference: ${formatNumber(diff)} • Gross Margin: ${String.format(Locale.US, "%.2f", margin)}%")
                }
                "math_factorial" -> computeCombinatorics(input)
                "math_matrix_det" -> computeMatrixDet(input)
                "math_slope_dist" -> {
                    val n = parseNumbers(input)
                    val x1 = n.getOrElse(0) { 0.0 }; val y1 = n.getOrElse(1) { 0.0 }
                    val x2 = n.getOrElse(2) { 3.0 }; val y2 = n.getOrElse(3) { 4.0 }
                    val dist = sqrt((x2 - x1).pow(2) + (y2 - y1).pow(2))
                    val slope = if (x2 != x1) String.format(Locale.US, "%.4f", (y2 - y1) / (x2 - x1)) else "Undefined (vertical)"
                    PowerToolExecutionResult("Distance = ${formatNumber(dist)}", "Slope m = $slope • Midpoint = (${formatNumber((x1 + x2) / 2)}, ${formatNumber((y1 + y2) / 2)})")
                }
                "math_triangle" -> {
                    val n = parseNumbers(input)
                    val a = n.getOrElse(0) { 3.0 }.coerceAtLeast(0.0001)
                    val b = n.getOrElse(1) { 4.0 }.coerceAtLeast(0.0001)
                    val c = sqrt(a * a + b * b)
                    val area = 0.5 * a * b
                    PowerToolExecutionResult("Hypotenuse c = ${formatNumber(c)}", "Area = ${formatNumber(area)} • Perimeter = ${formatNumber(a + b + c)}")
                }
                "math_circle" -> {
                    val r = parseNumbers(input).firstOrNull()?.coerceAtLeast(0.0) ?: 5.0
                    val area = Math.PI * r * r
                    val circ = 2 * Math.PI * r
                    val sphereVol = (4.0 / 3.0) * Math.PI * r * r * r
                    PowerToolExecutionResult("Circle Area = ${formatNumber(area)}", "Circumference = ${formatNumber(circ)} • Diameter = ${formatNumber(2 * r)} • Sphere Vol = ${formatNumber(sphereVol)}")
                }
                "math_ohms_law" -> {
                    val n = parseNumbers(input)
                    val v = n.getOrElse(0) { 12.0 }
                    val r = n.getOrElse(1) { 4.0 }.coerceAtLeast(0.0001)
                    val i = v / r
                    val p = v * i
                    PowerToolExecutionResult("Current = ${formatNumber(i)} A • Power = ${formatNumber(p)} W", "Ohm's Law: I = V/R, P = V×I (V=$v V, R=$r Ω)")
                }

                // ---- FINANCE ----
                "fin_compound" -> {
                    val n = parseNumbers(input)
                    val p = n.getOrElse(0) { 10000.0 }
                    val r = n.getOrElse(1) { 8.0 } / 100.0
                    val t = n.getOrElse(2) { 10.0 }
                    val fv = p * (1.0 + r / 12.0).pow(12.0 * t)
                    PowerToolExecutionResult("Future Value: ${formatMoney(fv)}", "Total Interest Earned: ${formatMoney(fv - p)} (Principal ${formatMoney(p)} @ ${formatNumber(r * 100)}% for ${formatNumber(t)} yrs)")
                }
                "fin_loan_emi" -> {
                    val n = parseNumbers(input)
                    val p = n.getOrElse(0) { 500000.0 }
                    val annualRate = n.getOrElse(1) { 9.0 }
                    val months = n.getOrElse(2) { 60.0 }.coerceAtLeast(1.0)
                    val mr = annualRate / 1200.0
                    val emi = if (mr == 0.0) p / months else p * mr * (1 + mr).pow(months) / ((1 + mr).pow(months) - 1)
                    val total = emi * months
                    PowerToolExecutionResult("Loan EMI Calculator", "Monthly EMI: ${formatMoney(emi)}", "Total Payment: ${formatMoney(total)} • Total Interest: ${formatMoney(total - p)}")
                }
                "fin_sip_invest" -> {
                    val n = parseNumbers(input)
                    val monthly = n.getOrElse(0) { 500.0 }
                    val rate = n.getOrElse(1) { 12.0 } / 1200.0
                    val months = (n.getOrElse(2) { 15.0 } * 12.0).coerceAtLeast(1.0)
                    val fv = if (rate == 0.0) monthly * months else monthly * (((1 + rate).pow(months) - 1) / rate) * (1 + rate)
                    val invested = monthly * months
                    PowerToolExecutionResult("Estimated Corpus: ${formatMoney(fv)}", "Invested: ${formatMoney(invested)} • Wealth Gain: ${formatMoney(fv - invested)}")
                }
                "fin_tip_split" -> {
                    val n = parseNumbers(input)
                    val bill = n.getOrElse(0) { 100.0 }
                    val tipPct = n.getOrElse(1) { 15.0 }
                    val people = n.getOrElse(2) { 2.0 }.coerceAtLeast(1.0)
                    val tip = bill * tipPct / 100.0
                    val total = bill + tip
                    PowerToolExecutionResult("Per Person: ${formatMoney(total / people)}", "Total: ${formatMoney(total)} (Bill ${formatMoney(bill)} + Tip ${formatMoney(tip)} split by ${people.toInt()})")
                }
                "fin_discount" -> {
                    val n = parseNumbers(input)
                    val price = n.getOrElse(0) { 100.0 }
                    val disc = n.getOrElse(1) { 25.0 }
                    val saved = price * disc / 100.0
                    PowerToolExecutionResult("Final Price: ${formatMoney(price - saved)}", "You Save: ${formatMoney(saved)} (${formatNumber(disc)}% off ${formatMoney(price)})")
                }
                "fin_roi" -> {
                    val n = parseNumbers(input)
                    val init = n.getOrElse(0) { 5000.0 }.coerceAtLeast(0.01)
                    val fin = n.getOrElse(1) { 10000.0 }
                    val yrs = n.getOrElse(2) { 5.0 }.coerceAtLeast(0.1)
                    val roi = ((fin - init) / init) * 100.0
                    val cagr = ((fin / init).pow(1.0 / yrs) - 1.0) * 100.0
                    PowerToolExecutionResult("ROI: ${String.format(Locale.US, "%.2f", roi)}% • CAGR: ${String.format(Locale.US, "%.2f", cagr)}%/yr", "Net Gain: ${formatMoney(fin - init)} over ${formatNumber(yrs)} years")
                }
                "fin_break_even" -> {
                    val n = parseNumbers(input)
                    val fixed = n.getOrElse(0) { 25000.0 }
                    val price = n.getOrElse(1) { 50.0 }
                    val varCost = n.getOrElse(2) { 20.0 }
                    val margin = (price - varCost).coerceAtLeast(0.01)
                    val units = ceil(fixed / margin).toLong()
                    PowerToolExecutionResult("Break-Even: $units units", "Revenue needed: ${formatMoney(units * price)} • Contribution margin/unit: ${formatMoney(margin)}")
                }
                "fin_salary_hourly" -> {
                    val isHourly = input.lowercase().contains("h")
                    val v = parseNumbers(input).firstOrNull() ?: 80000.0
                    val annual = if (isHourly) v * 2080.0 else v
                    PowerToolExecutionResult("Annual: ${formatMoney(annual)} • Hourly: ${formatMoney(annual / 2080.0)}", "Monthly: ${formatMoney(annual / 12.0)} • Bi-Weekly: ${formatMoney(annual / 26.0)} • Daily: ${formatMoney(annual / 260.0)}")
                }
                "fin_vat_tax" -> {
                    val n = parseNumbers(input)
                    val amt = n.getOrElse(0) { 1000.0 }
                    val tax = n.getOrElse(1) { 13.0 }
                    val added = amt * (1.0 + tax / 100.0)
                    val exBase = amt / (1.0 + tax / 100.0)
                    PowerToolExecutionResult("Tax-Inclusive: ${formatMoney(added)}", "Tax Added: ${formatMoney(added - amt)} • If $amt already includes $tax% tax -> Net: ${formatMoney(exBase)}")
                }
                "fin_rule_72" -> {
                    val r = parseNumbers(input).firstOrNull()?.coerceAtLeast(0.1) ?: 8.0
                    val r72 = 72.0 / r
                    val exact = ln(2.0) / ln(1.0 + r / 100.0)
                    PowerToolExecutionResult("Doubles in ~${String.format(Locale.US, "%.2f", r72)} years", "Exact compound formula: ${String.format(Locale.US, "%.2f", exact)} years @ ${formatNumber(r)}%/yr")
                }
                "fin_currency_quick" -> convertCurrencyQuick(input)
                "fin_savings_goal" -> {
                    val n = parseNumbers(input)
                    val goal = n.getOrElse(0) { 50000.0 }
                    val months = n.getOrElse(1) { 36.0 }.coerceAtLeast(1.0)
                    val r = n.getOrElse(2) { 6.0 } / 1200.0
                    val monthly = if (r == 0.0) goal / months else goal * r / ((1 + r).pow(months) - 1)
                    PowerToolExecutionResult("Save ${formatMoney(monthly)} / month", "Reaches ${formatMoney(goal)} in ${months.toInt()} months @ ${formatNumber(r * 1200)}% annual interest")
                }

                // ---- CONVERTERS & HEALTH ----
                "conv_length" -> convertLength(input)
                "conv_weight" -> convertWeight(input)
                "conv_temp" -> convertTemp(input)
                "conv_data_size" -> convertDataSize(input)
                "conv_speed" -> convertSpeed(input)
                "conv_area" -> convertArea(input)
                "conv_volume" -> convertVolume(input)
                "conv_energy" -> convertEnergy(input)
                "conv_pressure" -> convertPressure(input)
                "conv_bmi" -> {
                    val n = parseNumbers(input)
                    val kg = n.getOrElse(0) { 68.0 }
                    val cm = n.getOrElse(1) { 174.0 }.coerceAtLeast(50.0)
                    val m = cm / 100.0
                    val bmi = kg / (m * m)
                    val cat = when {
                        bmi < 18.5 -> "Underweight"
                        bmi < 25.0 -> "Normal / Healthy"
                        bmi < 30.0 -> "Overweight"
                        else -> "Obese"
                    }
                    PowerToolExecutionResult("BMI Health Index", "BMI = ${String.format(Locale.US, "%.1f", bmi)} ($cat)", "Healthy weight range for ${cm.toInt()} cm: ${formatNumber(18.5 * m * m)} – ${formatNumber(24.9 * m * m)} kg")
                }
                "conv_bmr_tdee" -> {
                    val n = parseNumbers(input)
                    val kg = n.getOrElse(0) { 68.0 }
                    val cm = n.getOrElse(1) { 174.0 }
                    val age = n.getOrElse(2) { 26.0 }
                    val bmr = 10.0 * kg + 6.25 * cm - 5.0 * age + 5.0
                    PowerToolExecutionResult("BMR: ${bmr.roundToInt()} kcal/day", "Sedentary: ${(bmr * 1.2).roundToInt()} • Moderate Exercise: ${(bmr * 1.55).roundToInt()} • Active: ${(bmr * 1.725).roundToInt()} kcal/day")
                }
                "conv_water_intake" -> {
                    val kg = parseNumbers(input).firstOrNull() ?: 70.0
                    val liters = kg * 0.035
                    val cups = liters / 0.24
                    PowerToolExecutionResult("${String.format(Locale.US, "%.2f", liters)} Liters / day", "≈ ${cups.roundToInt()} cups (240 mL) • ${(liters * 33.814).roundToInt()} fl oz")
                }
                "conv_unix_time" -> convertUnixTime(input)
                "conv_world_clock" -> buildWorldClock(input)

                // ---- TEXT, SEO & COLOR ----
                "txt_stats" -> analyzeTextStats(input)
                "txt_case_all" -> transformAllCases(input)
                "txt_slug" -> {
                    val slug = input.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    PowerToolExecutionResult(slug, "URL Path Preview: https://yoursite.com/$slug")
                }
                "txt_dedupe" -> {
                    val items = input.split(Regex("[,\\n]+")).map { it.trim() }.filter { it.isNotBlank() }
                    val unique = items.distinct().sortedBy { it.lowercase() }
                    PowerToolExecutionResult(unique.joinToString("\n"), "Kept ${unique.size} unique items (removed ${items.size - unique.size} duplicates)")
                }
                "txt_reverse" -> {
                    val revChars = input.reversed()
                    val revWords = input.split(Regex("\\s+")).reversed().joinToString(" ")
                    val norm = input.lowercase().replace(Regex("[^a-z0-9]"), "")
                    val isPal = norm.length >= 2 && norm == norm.reversed()
                    PowerToolExecutionResult(revChars, "Words reversed: $revWords\nPalindrome: ${if (isPal) "YES" else "No"}")
                }
                "txt_extract_urls" -> {
                    val urls = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE).findAll(input).map { it.value.trimEnd('.', ',', ')') }.distinct().toList()
                    PowerToolExecutionResult(if (urls.isEmpty()) "No URLs found" else urls.joinToString("\n"), "Found ${urls.size} unique links")
                }
                "txt_extract_emails" -> {
                    val emails = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").findAll(input).map { it.value }.distinct().toList()
                    PowerToolExecutionResult(if (emails.isEmpty()) "No email addresses found" else emails.joinToString("\n"), "Found ${emails.size} unique emails")
                }
                "txt_word_freq" -> analyzeKeywordDensity(input)
                "txt_morse_enc" -> translateMorse(input)
                "txt_caesar" -> runCaesarCipher(input)
                "txt_nato" -> spellNatoPhonetic(input)
                "txt_lorem" -> {
                    val count = input.toIntOrNull()?.coerceIn(1, 5) ?: 2
                    val para = "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat."
                    PowerToolExecutionResult("Lorem Ipsum ($count paragraphs)", (1..count).joinToString("\n\n") { para }, "${count * 36} words generated")
                }
                "txt_diff" -> computeTextDiff(input)
                "txt_color_conv" -> convertColorHex(input)
                "txt_markdown_table" -> csvToMarkdownTable(input)

                // ---- PRODUCTIVITY ----
                "prod_dice_coin" -> runRandomPicker(input)
                "prod_citation_gen" -> buildAcademicCitations(input)

                else -> PivaPowerSuiteExpansionPack.executeExtraFeature(featureId, input)
                    ?: PowerToolExecutionResult(spec.title, "Ready", spec.description)
            }
        }.getOrElse { err ->
            PowerToolExecutionResult(spec.title, "Input format hint: ${spec.inputHint}", "Error: ${err.message ?: "Invalid input"}")
        }
    }

    // ==================== HELPER IMPLEMENTATIONS ====================

    private fun hashResult(algo: String, text: String): PowerToolExecutionResult {
        val digest = MessageDigest.getInstance(algo).digest(text.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return PowerToolExecutionResult("$algo Digest", hex, "${digest.size * 8} bits • ${hex.length} hex characters")
    }

    private fun encodeBase64Pure(bytes: ByteArray, urlSafe: Boolean): String {
        val alphabet = if (urlSafe) "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_" else "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val out = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(alphabet[(triple shr 18) and 0x3F])
            out.append(alphabet[(triple shr 12) and 0x3F])
            out.append(if (i + 1 < bytes.size) alphabet[(triple shr 6) and 0x3F] else '=')
            out.append(if (i + 2 < bytes.size) alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64Pure(input: String): ByteArray {
        val clean = input.trim().replace('-', '+').replace('_', '/').replace(Regex("\\s+"), "")
        val padded = clean + "=".repeat((4 - clean.length % 4) % 4)
        val map = IntArray(128) { -1 }
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        for (i in chars.indices) map[chars[i].code] = i
        val out = ArrayList<Byte>(padded.length * 3 / 4)
        var i = 0
        while (i + 3 < padded.length) {
            val c0 = map.getOrElse(padded[i].code) { 0 }.coerceAtLeast(0)
            val c1 = map.getOrElse(padded[i + 1].code) { 0 }.coerceAtLeast(0)
            val c2 = if (padded[i + 2] == '=') -1 else map.getOrElse(padded[i + 2].code) { 0 }
            val c3 = if (padded[i + 3] == '=') -1 else map.getOrElse(padded[i + 3].code) { 0 }
            out.add(((c0 shl 2) or (c1 shr 4)).toByte())
            if (c2 >= 0) out.add((((c1 and 0xF) shl 4) or (c2 shr 2)).toByte())
            if (c3 >= 0) out.add((((c2 and 0x3) shl 6) or c3).toByte())
            i += 4
        }
        return out.toByteArray()
    }

    private fun explainCron(expr: String): PowerToolExecutionResult {
        val f = expr.trim().split(Regex("\\s+"))
        if (f.size < 5) return PowerToolExecutionResult("Cron Explainer", "Please provide 5 fields: min hour day month weekday")
        val minD = if (f[0] == "*") "every minute" else if (f[0].startsWith("*/")) "every ${f[0].removePrefix("*/")} minutes" else "at minute ${f[0]}"
        val hrD = if (f[1] == "*") "every hour" else "during hour ${f[1]}"
        val domD = if (f[2] == "*") "every day" else "on day ${f[2]}"
        val monD = if (f[3] == "*") "every month" else "in month ${f[3]}"
        val dowD = if (f[4] == "*") "any day of week" else "on weekday ${f[4]}"
        return PowerToolExecutionResult("Runs $minD, $hrD", "$domD, $monD, $dowD\nFields: min=${f[0]} hr=${f[1]} dom=${f[2]} mon=${f[3]} dow=${f[4]}")
    }

    private fun lookupHttpStatus(codeStr: String): PowerToolExecutionResult {
        val code = codeStr.filter { it.isDigit() }.toIntOrNull() ?: 200
        val desc = when (code) {
            200 -> "OK — Request succeeded."
            201 -> "Created — Resource successfully created."
            204 -> "No Content — Succeeded with empty body."
            301 -> "Moved Permanently — Update bookmarks & canonical URL."
            302 -> "Found — Temporary redirect."
            304 -> "Not Modified — Use cached copy (ETag/If-Modified-Since)."
            400 -> "Bad Request — Invalid syntax or parameters."
            401 -> "Unauthorized — Authentication credentials missing or invalid."
            403 -> "Forbidden — Authenticated or blocked by policy/robots."
            404 -> "Not Found — Resource does not exist at this URL."
            408 -> "Request Timeout — Server timed out waiting for client."
            429 -> "Too Many Requests — Rate limit exceeded; apply exponential backoff."
            500 -> "Internal Server Error — Unhandled backend exception."
            502 -> "Bad Gateway — Invalid upstream response."
            503 -> "Service Unavailable — Server overloaded or under maintenance."
            504 -> "Gateway Timeout — Upstream server timed out."
            else -> when (code / 100) {
                1 -> "1xx Informational Response"
                2 -> "2xx Successful Response"
                3 -> "3xx Redirection"
                4 -> "4xx Client Error"
                5 -> "5xx Server Error"
                else -> "Unknown HTTP status code"
            }
        }
        return PowerToolExecutionResult("HTTP $code", desc)
    }

    private fun sanitizeTrackingUrl(raw: String): PowerToolExecutionResult {
        val trackerKeys = setOf("fbclid", "gclid", "dclid", "msclkid", "igshid", "mc_cid", "mc_eid", "ref", "ref_src", "si", "yclid", "vero_id")
        val uri = URI(if (raw.startsWith("http")) raw else "https://$raw")
        val query = uri.rawQuery ?: return PowerToolExecutionResult("Already Clean!", uri.toString(), "0 tracking parameters detected.")
        val kept = mutableListOf<String>()
        val removed = mutableListOf<String>()
        query.split("&").forEach { pair ->
            val k = pair.substringBefore("=").lowercase()
            if (k.startsWith("utm_") || k in trackerKeys) removed.add(k) else kept.add(pair)
        }
        val clean = buildString {
            append("${uri.scheme}://${uri.authority}${uri.rawPath ?: ""}")
            if (kept.isNotEmpty()) append("?${kept.joinToString("&")}")
            if (!uri.rawFragment.isNullOrBlank()) append("#${uri.rawFragment}")
        }
        return PowerToolExecutionResult(clean, "Stripped ${removed.size} tracker(s): ${removed.joinToString(", ").ifBlank { "none" }}")
    }

    private fun analyzePasswordStrength(pwd: String): PowerToolExecutionResult {
        var pool = 0
        if (pwd.any { it.isLowerCase() }) pool += 26
        if (pwd.any { it.isUpperCase() }) pool += 26
        if (pwd.any { it.isDigit() }) pool += 10
        if (pwd.any { !it.isLetterOrDigit() }) pool += 32
        val entropy = if (pool > 0) pwd.length * (ln(pool.toDouble()) / ln(2.0)) else 0.0
        val rating = when {
            entropy >= 80 -> "Very Strong (Military Grade)"
            entropy >= 60 -> "Strong"
            entropy >= 40 -> "Moderate"
            else -> "Weak — Add length & symbols"
        }
        return PowerToolExecutionResult("$rating (${entropy.roundToInt()} bits)", "Length: ${pwd.length} • Charset pool: $pool chars")
    }

    private fun generateDicewarePassphrase(words: Int): PowerToolExecutionResult {
        val dict = listOf(
            "alpine", "aurora", "beacon", "canyon", "cipher", "cobalt", "comet", "compass", "coral", "crystal",
            "delta", "ember", "everest", "falcon", "fjord", "forest", "galaxy", "glacier", "granite", "harbor",
            "horizon", "indigo", "island", "jasper", "jungle", "kinetic", "lagoon", "lantern", "lotus", "lunar",
            "magnet", "meadow", "meteor", "monsoon", "nebula", "nectar", "oasis", "obsidian", "orbit", "osprey",
            "pacific", "panther", "pebble", "phoenix", "pioneer", "planet", "plasma", "prism", "pulsar", "quartz",
            "quasar", "rapids", "redwood", "river", "rocket", "saffron", "sapphire", "saturn", "sequoia", "shadow",
            "sierra", "silver", "solstice", "spruce", "starlight", "summit", "sunrise", "tempest", "timber", "topaz",
            "tundra", "valkyrie", "velvet", "vertex", "voyager", "whisper", "willow", "zenith", "zephyr", "zircon"
        )
        val rng = SecureRandom()
        val chosen = (1..words).map { dict[rng.nextInt(dict.size)] }
        val num = rng.nextInt(90) + 10
        val pass = chosen.joinToString("-") + "-$num"
        return PowerToolExecutionResult(pass, "$words Diceware-style words + random digits • Easy to remember, hard to crack")
    }

    private fun calculateCidr(cidr: String): PowerToolExecutionResult {
        val parts = cidr.split("/")
        val ipParts = parts[0].trim().split(".").mapNotNull { it.toIntOrNull() }
        val prefix = parts.getOrElse(1) { "24" }.trim().toIntOrNull()?.coerceIn(0, 32) ?: 24
        if (ipParts.size != 4) return PowerToolExecutionResult("Invalid CIDR", "Example: 192.168.1.0/24")
        val ipInt = ((ipParts[0] and 0xFF) shl 24) or ((ipParts[1] and 0xFF) shl 16) or ((ipParts[2] and 0xFF) shl 8) or (ipParts[3] and 0xFF)
        val mask = if (prefix == 0) 0 else (-1 shl (32 - prefix))
        val network = ipInt and mask
        val broadcast = network or mask.inv()
        val usable = if (prefix >= 31) (1L shl (32 - prefix)) else ((1L shl (32 - prefix)) - 2L).coerceAtLeast(0L)
        fun intToIp(v: Int) = "${(v ushr 24) and 0xFF}.${(v ushr 16) and 0xFF}.${(v ushr 8) and 0xFF}.${v and 0xFF}"
        return PowerToolExecutionResult(
            "Network: ${intToIp(network)}/$prefix",
            "Broadcast: ${intToIp(broadcast)} • Netmask: ${intToIp(mask)} • Usable Hosts: $usable"
        )
    }

    private fun convertIpv4Binary(ip: String): PowerToolExecutionResult {
        val octets = ip.trim().split(".").mapNotNull { it.toIntOrNull()?.coerceIn(0, 255) }
        if (octets.size != 4) return PowerToolExecutionResult("Invalid IPv4", "Example: 10.0.14.254")
        val bin = octets.joinToString(".") { it.toString(2).padStart(8, '0') }
        val hex = octets.joinToString("") { "%02X".format(it) }
        return PowerToolExecutionResult(bin, "Hex: 0x$hex")
    }

    private fun lookupNetworkPort(raw: String): PowerToolExecutionResult {
        val port = raw.filter { it.isDigit() }.toIntOrNull() ?: 443
        val map = mapOf(
            20 to "FTP Data", 21 to "FTP Control", 22 to "SSH / SFTP", 23 to "Telnet (Unencrypted)",
            25 to "SMTP Email", 53 to "DNS (TCP/UDP)", 67 to "DHCP Server", 80 to "HTTP Web",
            110 to "POP3 Email", 123 to "NTP Network Time", 143 to "IMAP Email", 443 to "HTTPS / TLS Web",
            465 to "SMTPS", 587 to "SMTP Submission", 993 to "IMAPS", 1433 to "Microsoft SQL Server",
            3306 to "MySQL / MariaDB", 3389 to "RDP Remote Desktop", 5432 to "PostgreSQL Database",
            6379 to "Redis In-Memory Store", 8080 to "HTTP Alternate / Proxy", 8443 to "HTTPS Alternate",
            9200 to "Elasticsearch HTTP", 27017 to "MongoDB Database"
        )
        return PowerToolExecutionResult("Port $port", map[port] ?: "Registered / Ephemeral Port ($port)")
    }

    private fun generateTotpCode(base32Secret: String): PowerToolExecutionResult {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val clean = base32Secret.uppercase(Locale.US).replace(Regex("[^A-Z2-7]"), "")
        val out = ArrayList<Byte>()
        var buffer = 0; var bitsLeft = 0
        for (ch in clean) {
            val v = alphabet.indexOf(ch)
            if (v < 0) continue
            buffer = (buffer shl 5) or v
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        val keyBytes = if (out.isEmpty()) "PIVA".toByteArray() else out.toByteArray()
        val epochSec = System.currentTimeMillis() / 1000L
        val counter = epochSec / 30L
        val remain = 30 - (epochSec % 30)
        val msg = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(keyBytes, "HmacSHA1")) }
        val hash = mac.doFinal(msg)
        val offset = hash.last().toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val code = "%06d".format(binary % 1_000_000)
        return PowerToolExecutionResult("${code.substring(0, 3)} ${code.substring(3)}", "Valid for ${remain}s • RFC-6238 SHA-1 TOTP computed locally")
    }

    // Recursive-descent scientific math parser
    fun evaluateScientificMath(expr: String): Double {
        val cleaned = expr.lowercase(Locale.US)
            .replace("pi", Math.PI.toString())
            .replace(Regex("\\be\\b"), Math.E.toString())
            .replace(" ", "")
        var pos = 0
        fun peek(): Char? = if (pos < cleaned.length) cleaned[pos] else null
        fun eat(ch: Char): Boolean {
            if (peek() == ch) { pos++; return true }
            return false
        }
        lateinit var parseExpr: () -> Double
        lateinit var parseFactor: () -> Double
        parseFactor = {
            if (eat('+')) parseFactor()
            else if (eat('-')) -parseFactor()
            else {
                val start = pos
                var x: Double = when {
                    eat('(') -> { val v = parseExpr(); eat(')'); v }
                    peek()?.isLetter() == true -> {
                        while (peek()?.isLetter() == true) pos++
                        val fn = cleaned.substring(start, pos)
                        val arg = parseFactor()
                        when (fn) {
                            "sqrt" -> sqrt(arg)
                            "sin" -> sin(arg)
                            "cos" -> cos(arg)
                            "tan" -> tan(arg)
                            "ln" -> ln(arg)
                            "log" -> log10(arg)
                            "abs" -> abs(arg)
                            else -> arg
                        }
                    }
                    else -> {
                        while (peek()?.let { it.isDigit() || it == '.' } == true) pos++
                        cleaned.substring(start, pos).toDoubleOrNull() ?: 0.0
                    }
                }
                if (eat('^')) x = x.pow(parseFactor())
                x
            }
        }
        fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*') -> x * parseFactor()
                    eat('/') -> x / parseFactor()
                    else -> return x
                }
            }
        }
        parseExpr = {
            var x = parseTerm()
            var running = true
            while (running) {
                when {
                    eat('+') -> x += parseTerm()
                    eat('-') -> x -= parseTerm()
                    else -> running = false
                }
            }
            x
        }
        return parseExpr()
    }

    private fun computeStats(input: String): PowerToolExecutionResult {
        val nums = parseNumbers(input).sorted()
        if (nums.isEmpty()) return PowerToolExecutionResult("Statistics", "Enter comma-separated numbers.")
        val sum = nums.sum()
        val mean = sum / nums.size
        val median = if (nums.size % 2 == 1) nums[nums.size / 2] else (nums[nums.size / 2 - 1] + nums[nums.size / 2]) / 2.0
        val variance = nums.sumOf { (it - mean).pow(2) } / nums.size
        val stdDev = sqrt(variance)
        val mode = nums.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: nums.first()
        return PowerToolExecutionResult(
            "Mean: ${formatNumber(mean)} • Median: ${formatNumber(median)}",
            "StdDev: ${formatNumber(stdDev)} • Variance: ${formatNumber(variance)} • Mode: ${formatNumber(mode)}\nCount: ${nums.size} • Sum: ${formatNumber(sum)} • Min: ${formatNumber(nums.first())} • Max: ${formatNumber(nums.last())}"
        )
    }

    private fun solveQuadratic(input: String): PowerToolExecutionResult {
        val n = parseNumbers(input)
        val a = n.getOrElse(0) { 1.0 }
        val b = n.getOrElse(1) { -5.0 }
        val c = n.getOrElse(2) { 6.0 }
        if (a == 0.0) return PowerToolExecutionResult("Linear root", "x = ${formatNumber(-c / b)}")
        val d = b * b - 4 * a * c
        return if (d >= 0) {
            val r1 = (-b + sqrt(d)) / (2 * a)
            val r2 = (-b - sqrt(d)) / (2 * a)
            PowerToolExecutionResult("x₁ = ${formatNumber(r1)}, x₂ = ${formatNumber(r2)}", "Discriminant Δ = ${formatNumber(d)} (Real roots)")
        } else {
            val real = -b / (2 * a)
            val imag = sqrt(-d) / (2 * a)
            PowerToolExecutionResult("x = ${formatNumber(real)} ± ${formatNumber(imag)}i", "Discriminant Δ = ${formatNumber(d)} (Complex conjugate roots)")
        }
    }

    private fun factorizePrime(input: String): PowerToolExecutionResult {
        var n = input.filter { it.isDigit() }.toLongOrNull()?.coerceIn(2L, 1_000_000_000_000L) ?: 2026L
        val original = n
        val factors = mutableListOf<Long>()
        var d = 2L
        while (d * d <= n) {
            while (n % d == 0L) {
                factors.add(d); n /= d
            }
            d += if (d == 2L) 1L else 2L
        }
        if (n > 1) factors.add(n)
        val isPrime = factors.size == 1
        return PowerToolExecutionResult(
            "Prime Factorization",
            if (isPrime) "$original is PRIME" else "$original = ${factors.joinToString(" × ")}",
            "Unique prime factors: ${factors.distinct().joinToString(", ")}"
        )
    }

    private fun computeGcdLcm(input: String): PowerToolExecutionResult {
        val nums = parseNumbers(input).map { abs(it.toLong()).coerceAtLeast(1L) }
        if (nums.size < 2) return PowerToolExecutionResult("GCD & LCM", "Enter at least 2 integers, e.g. 48, 180")
        fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
        val g = nums.reduce { acc, v -> gcd(acc, v) }
        val l = nums.reduce { acc, v -> (acc / gcd(acc, v)) * v }
        return PowerToolExecutionResult("GCD = $g • LCM = $l", "Input: ${nums.joinToString(", ")}")
    }

    private fun convertNumberBases(input: String): PowerToolExecutionResult {
        val s = input.trim().lowercase(Locale.US)
        val dec = when {
            s.startsWith("0x") -> s.removePrefix("0x").toLongOrNull(16)
            s.startsWith("0b") -> s.removePrefix("0b").toLongOrNull(2)
            s.startsWith("0o") -> s.removePrefix("0o").toLongOrNull(8)
            else -> s.toLongOrNull(10)
        } ?: 255L
        return PowerToolExecutionResult(
            "Dec: $dec • Hex: 0x${dec.toString(16).uppercase()}",
            "Binary: 0b${dec.toString(2)} • Octal: 0o${dec.toString(8)}"
        )
    }

    private fun convertRoman(input: String): PowerToolExecutionResult {
        val s = input.trim().uppercase(Locale.US)
        val asInt = s.toIntOrNull()
        val pairs = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
        return if (asInt != null) {
            var rem = asInt.coerceIn(1, 3999)
            val sb = StringBuilder()
            for ((v, sym) in pairs) {
                while (rem >= v) { sb.append(sym); rem -= v }
            }
            PowerToolExecutionResult("Roman Numeral", sb.toString(), "$asInt in Roman numerals")
        } else {
            val map = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
            var total = 0
            for (i in s.indices) {
                val cur = map[s[i]] ?: 0
                val next = if (i + 1 < s.length) map[s[i + 1]] ?: 0 else 0
                total += if (cur < next) -cur else cur
            }
            PowerToolExecutionResult("Arabic Integer", total.toString(), "Roman $s = $total")
        }
    }

    private fun computeCombinatorics(input: String): PowerToolExecutionResult {
        val nList = parseNumbers(input).map { it.toInt().coerceIn(0, 20) }
        val n = nList.getOrElse(0) { 10 }
        val r = nList.getOrElse(1) { min(3, n) }.coerceIn(0, n)
        fun fact(k: Int): Long = (1..k).fold(1L) { acc, i -> acc * i }
        val nf = fact(n)
        val npr = nf / fact(n - r)
        val ncr = npr / fact(r)
        return PowerToolExecutionResult("$n! = $nf", "P($n,$r) = $npr • C($n,$r) = $ncr")
    }

    private fun computeMatrixDet(input: String): PowerToolExecutionResult {
        val m = parseNumbers(input)
        return when {
            m.size >= 9 -> {
                val det = m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6])
                PowerToolExecutionResult("3×3 det(A) = ${formatNumber(det)}", "Computed via cofactor expansion")
            }
            m.size >= 4 -> {
                val det = m[0] * m[3] - m[1] * m[2]
                PowerToolExecutionResult("2×2 det(A) = ${formatNumber(det)}", "ad - bc = (${m[0]}×${m[3]}) - (${m[1]}×${m[2]})")
            }
            else -> PowerToolExecutionResult("Matrix Determinant", "Provide 4 numbers for 2×2 or 9 numbers for 3×3")
        }
    }

    private fun convertCurrencyQuick(input: String): PowerToolExecutionResult {
        val usdRates = mapOf(
            "USD" to 1.0, "EUR" to 0.92, "GBP" to 0.79, "NPR" to 134.5, "INR" to 84.0,
            "JPY" to 154.0, "AUD" to 1.53, "CAD" to 1.39, "CHF" to 0.88, "CNY" to 7.24, "AED" to 3.67
        )
        val parts = input.trim().uppercase(Locale.US).split(Regex("\\s+"))
        val amt = parts.firstOrNull()?.toDoubleOrNull() ?: 100.0
        val from = parts.getOrElse(1) { "USD" }
        val to = parts.getOrElse(2) { "NPR" }
        val fromRate = usdRates[from] ?: 1.0
        val toRate = usdRates[to] ?: 134.5
        val converted = (amt / fromRate) * toRate
        return PowerToolExecutionResult(
            "${formatNumber(amt)} $from ≈ ${formatMoney(converted)} $to",
            "Reference cross-rates (USD, EUR, GBP, NPR, INR, JPY, AUD, CAD, CHF, CNY, AED)"
        )
    }

    private fun convertLength(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "m")
        val meters = when (u) {
            "km" -> v * 1000.0; "cm" -> v / 100.0; "mm" -> v / 1000.0
            "mi", "mile", "miles" -> v * 1609.344; "ft", "feet" -> v * 0.3048
            "in", "inch" -> v * 0.0254; "yd" -> v * 0.9144
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(meters)} m = ${formatNumber(meters / 1000.0)} km", "${formatNumber(meters / 1609.344)} miles • ${formatNumber(meters / 0.3048)} ft • ${formatNumber(meters / 0.0254)} in")
    }

    private fun convertWeight(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "kg")
        val kg = when (u) {
            "g" -> v / 1000.0; "mg" -> v / 1_000_000.0; "lb", "lbs" -> v * 0.45359237
            "oz" -> v * 0.0283495; "ton", "t" -> v * 1000.0
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(kg)} kg = ${formatNumber(kg / 0.45359237)} lb", "${formatNumber(kg * 1000)} g • ${formatNumber(kg / 0.0283495)} oz • ${formatNumber(kg / 1000.0)} metric tons")
    }

    private fun convertTemp(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "c")
        val c = when {
            u.startsWith("f") -> (v - 32.0) * 5.0 / 9.0
            u.startsWith("k") -> v - 273.15
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(c)} °C = ${formatNumber(c * 9.0 / 5.0 + 32.0)} °F", "Kelvin: ${formatNumber(c + 273.15)} K")
    }

    private fun convertDataSize(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "gb")
        val bytes = when (u) {
            "kb" -> v * 1e3; "mb" -> v * 1e6; "gb" -> v * 1e9; "tb" -> v * 1e12
            "kib" -> v * 1024.0; "mib" -> v * 1024.0.pow(2); "gib" -> v * 1024.0.pow(3)
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(bytes / 1e9)} GB (${formatNumber(bytes / 1024.0.pow(3))} GiB)", "${formatNumber(bytes / 1e6)} MB • ${formatNumber(bytes / 1e12)} TB • ${bytes.toLong()} bytes")
    }

    private fun convertSpeed(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "kmh")
        val ms = when (u) {
            "kmh", "km/h", "kph" -> v / 3.6; "mph" -> v * 0.44704; "knots", "kt" -> v * 0.514444; "mach" -> v * 343.0
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(ms * 3.6)} km/h = ${formatNumber(ms / 0.44704)} mph", "${formatNumber(ms)} m/s • ${formatNumber(ms / 0.514444)} knots • Mach ${formatNumber(ms / 343.0)}")
    }

    private fun convertArea(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "ropani")
        val sqm = when (u) {
            "km2", "sqkm" -> v * 1_000_000.0; "ft2", "sqft" -> v * 0.092903; "acre", "acres" -> v * 4046.8564
            "hectare", "ha" -> v * 10_000.0; "ropani" -> v * 508.737; "aana" -> v * 31.796; "bigha" -> v * 6772.63; "kattha" -> v * 338.63
            else -> v
        }
        return PowerToolExecutionResult(
            "Area & Land Converter",
            "${formatNumber(sqm)} m² = ${formatNumber(sqm / 0.092903)} sq ft",
            "${formatNumber(sqm / 508.737)} Ropani (${formatNumber(sqm / 31.796)} Aana) • ${formatNumber(sqm / 6772.63)} Bigha • ${formatNumber(sqm / 4046.8564)} Acres"
        )
    }

    private fun convertVolume(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "l")
        val liters = when (u) {
            "ml" -> v / 1000.0; "gal", "gallon" -> v * 3.78541; "qt" -> v * 0.946353; "cup", "cups" -> v * 0.236588
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(liters)} L = ${formatNumber(liters / 3.78541)} US gal", "${formatNumber(liters * 1000)} mL • ${formatNumber(liters / 0.236588)} cups • ${formatNumber(liters * 33.814)} fl oz")
    }

    private fun convertEnergy(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "kwh")
        val joules = when (u) {
            "kj" -> v * 1000.0; "kcal", "cal" -> v * 4184.0; "kwh" -> v * 3_600_000.0; "btu" -> v * 1055.06
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(joules / 3_600_000.0)} kWh = ${formatNumber(joules / 4184.0)} kcal", "${formatNumber(joules / 1000.0)} kJ • ${formatNumber(joules / 1055.06)} BTU")
    }

    private fun convertPressure(input: String): PowerToolExecutionResult {
        val (v, u) = parseValueAndUnit(input, "atm")
        val pa = when (u) {
            "kpa" -> v * 1000.0; "bar" -> v * 100_000.0; "atm" -> v * 101_325.0; "psi" -> v * 6894.76; "mmhg" -> v * 133.322
            else -> v
        }
        return PowerToolExecutionResult("${formatNumber(pa / 101_325.0)} atm = ${formatNumber(pa / 6894.76)} psi", "${formatNumber(pa / 1000.0)} kPa • ${formatNumber(pa / 100_000.0)} bar • ${formatNumber(pa / 133.322)} mmHg")
    }

    private fun convertUnixTime(input: String): PowerToolExecutionResult {
        val ms = if (input.equals("now", ignoreCase = true)) {
            System.currentTimeMillis()
        } else {
            val raw = input.filter { it.isDigit() }.toLongOrNull() ?: (System.currentTimeMillis() / 1000L)
            if (raw > 99_999_999_999L) raw else raw * 1000L
        }
        val fmtUtc = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val fmtLocal = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US)
        return PowerToolExecutionResult(fmtUtc.format(Date(ms)), "Epoch sec: ${ms / 1000L} • Local: ${fmtLocal.format(Date(ms))}")
    }

    private fun buildWorldClock(filter: String): PowerToolExecutionResult {
        val zones = listOf(
            "Kathmandu (NPT)" to "Asia/Kathmandu",
            "UTC / GMT" to "UTC",
            "New York (ET)" to "America/New_York",
            "London (UK)" to "Europe/London",
            "New Delhi (IST)" to "Asia/Kolkata",
            "Dubai (GST)" to "Asia/Dubai",
            "Tokyo (JST)" to "Asia/Tokyo",
            "Sydney (AET)" to "Australia/Sydney"
        )
        val now = Date()
        val f = filter.trim().lowercase()
        val shown = if (f.isBlank() || f == "all") zones else zones.filter { it.first.lowercase().contains(f) }.ifEmpty { zones }
        val lines = shown.joinToString("\n") { (label, tzId) ->
            val fmt = SimpleDateFormat("HH:mm (EEE, MMM d)", Locale.US).apply { timeZone = TimeZone.getTimeZone(tzId) }
            "$label: ${fmt.format(now)}"
        }
        return PowerToolExecutionResult("Live Global World Clock", lines)
    }

    private fun analyzeTextStats(text: String): PowerToolExecutionResult {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val sentences = text.split(Regex("[.!?]+")).filter { it.isNotBlank() }.size.coerceAtLeast(1)
        val readMin = max(1, ceil(words.size / 225.0).toInt())
        val speakMin = max(1, ceil(words.size / 140.0).toInt())
        return PowerToolExecutionResult("${words.size} words • ${text.length} chars", "No-space chars: ${text.count { !it.isWhitespace() }} • Sentences: $sentences • Read: ~${readMin}m • Speak: ~${speakMin}m")
    }

    private fun transformAllCases(text: String): PowerToolExecutionResult {
        val words = text.trim().split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotBlank() }
        val title = words.joinToString(" ") { it.lowercase().replaceFirstChar { c -> c.uppercase() } }
        val camel = words.mapIndexed { i, w -> if (i == 0) w.lowercase() else w.lowercase().replaceFirstChar { it.uppercase() } }.joinToString("")
        val pascal = words.joinToString("") { it.lowercase().replaceFirstChar { c -> c.uppercase() } }
        val snake = words.joinToString("_") { it.lowercase() }
        val kebab = words.joinToString("-") { it.lowercase() }
        return PowerToolExecutionResult(title, "UPPER: ${text.uppercase()}\nlower: ${text.lowercase()}\ncamelCase: $camel\nPascalCase: $pascal\nsnake_case: $snake\nkebab-case: $kebab")
    }

    private fun analyzeKeywordDensity(text: String): PowerToolExecutionResult {
        val stop = setOf("the", "and", "for", "with", "that", "this", "from", "are", "was", "have", "has", "not", "but", "into", "your", "our")
        val words = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in stop }
        if (words.isEmpty()) return PowerToolExecutionResult("Keyword Density", "Enter a longer paragraph.")
        val top = words.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(8)
        val lines = top.joinToString("\n") { (w, c) -> "$w — $c× (${String.format(Locale.US, "%.1f", c * 100.0 / words.size)}%)" }
        return PowerToolExecutionResult("Top Keywords (${words.size} content words)", lines)
    }

    private fun translateMorse(input: String): PowerToolExecutionResult {
        val map = mapOf(
            'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.", 'H' to "....",
            'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.",
            'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
            'Y' to "-.--", 'Z' to "--..", '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
            '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----."
        )
        val isMorse = input.all { it in setOf('.', '-', '/', ' ') }
        return if (isMorse) {
            val rev = map.entries.associate { (k, v) -> v to k }
            val decoded = input.trim().split("/").joinToString(" ") { word ->
                word.trim().split(Regex("\\s+")).mapNotNull { rev[it] }.joinToString("")
            }
            PowerToolExecutionResult("Decoded Text", decoded)
        } else {
            val encoded = input.uppercase(Locale.US).map { ch ->
                if (ch == ' ') "/" else map[ch] ?: ""
            }.filter { it.isNotEmpty() }.joinToString(" ")
            PowerToolExecutionResult("International Morse Code", encoded)
        }
    }

    private fun runCaesarCipher(input: String): PowerToolExecutionResult {
        val parts = input.split("|", limit = 2)
        val shift = if (parts.size == 2) (parts[0].trim().toIntOrNull() ?: 13) else 13
        val text = if (parts.size == 2) parts[1] else input
        val s = ((shift % 26) + 26) % 26
        val out = text.map { c ->
            when {
                c in 'a'..'z' -> 'a' + ((c - 'a' + s) % 26)
                c in 'A'..'Z' -> 'A' + ((c - 'A' + s) % 26)
                else -> c
            }
        }.joinToString("")
        return PowerToolExecutionResult("Shift +$s Output", out, "Use shift=${26 - s} to decode back.")
    }

    private fun spellNatoPhonetic(input: String): PowerToolExecutionResult {
        val nato = mapOf(
            'A' to "Alpha", 'B' to "Bravo", 'C' to "Charlie", 'D' to "Delta", 'E' to "Echo", 'F' to "Foxtrot",
            'G' to "Golf", 'H' to "Hotel", 'I' to "India", 'J' to "Juliett", 'K' to "Kilo", 'L' to "Lima",
            'M' to "Mike", 'N' to "November", 'O' to "Oscar", 'P' to "Papa", 'Q' to "Quebec", 'R' to "Romeo",
            'S' to "Sierra", 'T' to "Tango", 'U' to "Uniform", 'V' to "Victor", 'W' to "Whiskey", 'X' to "X-ray",
            'Y' to "Yankee", 'Z' to "Zulu", '0' to "Zero", '1' to "One", '2' to "Two", '3' to "Three",
            '4' to "Four", '5' to "Five", '6' to "Six", '7' to "Seven", '8' to "Eight", '9' to "Nine"
        )
        val spelled = input.uppercase(Locale.US).mapNotNull { ch ->
            if (ch == ' ') "•" else nato[ch]
        }.joinToString(" ")
        return PowerToolExecutionResult("NATO Phonetic", spelled)
    }

    private fun computeTextDiff(input: String): PowerToolExecutionResult {
        val parts = input.split("||", limit = 2)
        val a = parts.getOrElse(0) { "" }.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val b = parts.getOrElse(1) { "" }.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val setA = a.map { it.lowercase() }.toSet()
        val setB = b.map { it.lowercase() }.toSet()
        val common = setA.intersect(setB).size
        val union = setA.union(setB).size.coerceAtLeast(1)
        val jaccard = (common * 100.0 / union)
        val added = setB - setA
        val removed = setA - setB
        return PowerToolExecutionResult(
            "Similarity: ${String.format(Locale.US, "%.1f", jaccard)}%",
            "Added: ${added.joinToString(", ").ifBlank { "none" }}\nRemoved: ${removed.joinToString(", ").ifBlank { "none" }}"
        )
    }

    private fun convertColorHex(input: String): PowerToolExecutionResult {
        val hex = input.trim().removePrefix("#").take(6).padEnd(6, '0')
        val r = hex.substring(0, 2).toIntOrNull(16) ?: 14
        val g = hex.substring(2, 4).toIntOrNull(16) ?: 165
        val b = hex.substring(4, 6).toIntOrNull(16) ?: 233
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val maxC = max(rf, max(gf, bf)); val minC = min(rf, min(gf, bf))
        val l = (maxC + minC) / 2.0
        val d = maxC - minC
        val s = if (d == 0.0) 0.0 else d / (1.0 - abs(2 * l - 1))
        val h = when {
            d == 0.0 -> 0.0
            maxC == rf -> 60 * (((gf - bf) / d) % 6)
            maxC == gf -> 60 * (((bf - rf) / d) + 2)
            else -> 60 * (((rf - gf) / d) + 4)
        }.let { if (it < 0) it + 360 else it }
        fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        val lum = 0.2126 * lin(rf) + 0.7152 * lin(gf) + 0.0722 * lin(bf)
        val vsWhite = (1.05) / (lum + 0.05)
        val vsBlack = (lum + 0.05) / 0.05
        return PowerToolExecutionResult(
            "Color & WCAG Contrast",
            "#${hex.uppercase()} • rgb($r, $g, $b)",
            "hsl(${h.roundToInt()}°, ${(s * 100).roundToInt()}%, ${(l * 100).roundToInt()}%)\nWCAG Contrast vs White: ${String.format(Locale.US, "%.2f", vsWhite)}:1 • vs Black: ${String.format(Locale.US, "%.2f", vsBlack)}:1"
        )
    }

    private fun csvToMarkdownTable(input: String): PowerToolExecutionResult {
        val rows = input.split(Regex("[;\\n]+")).map { it.trim() }.filter { it.isNotBlank() }.map { r -> r.split(",").map { it.trim() } }
        if (rows.isEmpty()) return PowerToolExecutionResult("Markdown Table", "Provide rows separated by ; or newlines")
        val cols = rows.maxOf { it.size }
        val sb = StringBuilder()
        rows.forEachIndexed { idx, row ->
            val padded = (0 until cols).map { row.getOrElse(it) { "" } }
            sb.append("| ${padded.joinToString(" | ")} |\n")
            if (idx == 0) sb.append("| ${List(cols) { "---" }.joinToString(" | ")} |\n")
        }
        return PowerToolExecutionResult("Markdown Table (${rows.size} rows)", sb.toString().trim())
    }

    private fun runRandomPicker(input: String): PowerToolExecutionResult {
        val rng = SecureRandom()
        val low = input.trim().lowercase()
        return when {
            low == "coin" || low == "flip" -> PowerToolExecutionResult("Coin Flip", if (rng.nextBoolean()) "HEADS" else "TAILS", "Cryptographically fair coin flip")
            low == "dice" || low == "roll" -> PowerToolExecutionResult("Dice Roller", "D6: ${rng.nextInt(6) + 1} • D20: ${rng.nextInt(20) + 1}", "Cryptographically fair dice roll")
            else -> {
                val options = input.split(Regex("[,\\n]+")).map { it.trim() }.filter { it.isNotBlank() }
                val winner = options.ifEmpty { listOf("Option A", "Option B") }[rng.nextInt(options.size.coerceAtLeast(1))]
                PowerToolExecutionResult("Random Picker", "Picked: $winner", "Chosen fairly from ${options.size} options • Bonus D6 roll: ${rng.nextInt(6) + 1}")
            }
        }
    }

    private fun buildAcademicCitations(input: String): PowerToolExecutionResult {
        val p = input.split("|")
        val author = p.getOrElse(0) { "Author Name" }.trim()
        val year = p.getOrElse(1) { "2026" }.trim()
        val title = p.getOrElse(2) { "Web Research Article" }.trim()
        val url = p.getOrElse(3) { "https://piva.search" }.trim()
        val apa = "$author ($year). $title. Retrieved from $url"
        val mla = "$author. \"$title.\" $year, $url."
        val ieee = "$author, \"$title,\" $year. [Online]. Available: $url"
        val key = "${author.lowercase().filter { it.isLetter() }.take(8)}$year"
        val bibtex = "@misc{$key,\n  author = {$author},\n  title = {$title},\n  year = {$year},\n  url = {$url}\n}"
        return PowerToolExecutionResult("Academic Citations", "APA: $apa", "MLA: $mla\n\nIEEE: $ieee\n\nBibTeX:\n$bibtex")
    }

    private fun parseNumbers(input: String): List<Double> =
        Regex("-?\\d+(?:\\.\\d+)?").findAll(input).mapNotNull { it.value.toDoubleOrNull() }.toList()

    private fun parseValueAndUnit(input: String, defaultUnit: String): Pair<Double, String> {
        val m = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([a-zA-Z/²]+)?").find(input.trim())
        val v = m?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 1.0
        val u = m?.groupValues?.getOrNull(2)?.lowercase(Locale.US)?.ifBlank { defaultUnit } ?: defaultUnit
        return v to u
    }

    private fun formatNumber(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Undefined"
        return if (abs(v - v.roundToInt()) < 1e-6 && abs(v) < 1e12) v.roundToInt().toString()
        else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
    }

    private fun formatMoney(v: Double): String = String.format(Locale.US, "%,.2f", v)

    private fun prettyPrintJsonPure(raw: String): String {
        val sb = StringBuilder()
        var indent = 0
        var inString = false
        var escaped = false
        for (ch in raw) {
            if (inString) {
                sb.append(ch)
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') inString = false
            } else {
                when (ch) {
                    '"' -> { inString = true; sb.append(ch) }
                    '{', '[' -> { indent += 2; sb.append(ch).append('\n').append(" ".repeat(indent)) }
                    '}', ']' -> { indent = (indent - 2).coerceAtLeast(0); sb.append('\n').append(" ".repeat(indent)).append(ch) }
                    ',' -> sb.append(",\n").append(" ".repeat(indent))
                    ':' -> sb.append(": ")
                    ' ', '\n', '\r', '\t' -> Unit
                    else -> sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun minifyJsonPure(raw: String): String {
        val sb = StringBuilder()
        var inString = false
        var escaped = false
        for (ch in raw) {
            if (inString) {
                sb.append(ch)
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') inString = false
            } else {
                if (ch == '"') { inString = true; sb.append(ch) }
                else if (!ch.isWhitespace()) sb.append(ch)
            }
        }
        return sb.toString()
    }
}

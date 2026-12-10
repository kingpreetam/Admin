package com.example.data.model

data class OfficialChapterSeed(
    val subject: SslcSubject,
    val chapterNumber: Int,
    val chapterName: String,
    val part: String
)

/**
 * Verified Karnataka SSLC (KTBS / KSEAB) Class 10 textbook chapters for 2026-27.
 * Used for admin syllabus initialization; admins can edit, reorder, add, or remove any chapter.
 */
object SslcSyllabusCatalog {

    val verifiedChapters: List<OfficialChapterSeed> = listOf(
        // 1. Mathematics (14 Chapters)
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 1, "Real Numbers", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 2, "Polynomials", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 3, "Pair of Linear Equations in Two Variables", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 4, "Quadratic Equations", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 5, "Arithmetic Progressions", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 6, "Triangles", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 7, "Coordinate Geometry", "Part 1"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 8, "Introduction to Trigonometry", "Part 2"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 9, "Some Applications of Trigonometry", "Part 2"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 10, "Circles", "Part 2"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 11, "Areas Related to Circles", "Part 2"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 12, "Surface Areas and Volumes", "Part 2"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 13, "Statistics", "Part 2"),
        OfficialChapterSeed(SslcSubject.MATHEMATICS, 14, "Probability", "Part 2"),

        // 2. Science (16 Chapters)
        OfficialChapterSeed(SslcSubject.SCIENCE, 1, "Chemical Reactions and Equations", "Chemistry"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 2, "Acids, Bases and Salts", "Chemistry"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 3, "Metals and Non-metals", "Chemistry"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 4, "Carbon and Its Compounds", "Chemistry"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 5, "Periodic Classification of Elements", "Chemistry"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 6, "Life Processes", "Biology"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 7, "Control and Coordination", "Biology"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 8, "How do Organisms Reproduce?", "Biology"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 9, "Heredity and Evolution", "Biology"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 10, "Light – Reflection and Refraction", "Physics"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 11, "The Human Eye and the Colourful World", "Physics"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 12, "Electricity", "Physics"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 13, "Magnetic Effects of Electric Current", "Physics"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 14, "Sources of Energy", "Physics"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 15, "Our Environment", "Environment"),
        OfficialChapterSeed(SslcSubject.SCIENCE, 16, "Sustainable Management of Natural Resources", "Environment"),

        // 3. Social Science (33 Chapters across 6 disciplines)
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 1, "The Advent of Europeans to India", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 2, "The Extension of British Rule", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 3, "The Impact of British Rule in India", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 4, "Opposition to British Rule in Karnataka", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 5, "Social and Religious Reformation Movements", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 6, "The First War of Indian Independence (1857)", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 7, "Freedom Movement", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 8, "Era of Gandhi and National Movement", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 9, "Post-Independent India", "History"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 10, "The Problems of India and their Solutions", "Political Science"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 11, "Indian Foreign Policy", "Political Science"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 12, "India's Relationship with Other Countries", "Political Science"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 13, "Global Problems and India's Role", "Political Science"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 14, "International Institutions", "Political Science"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 15, "Social Stratification", "Sociology"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 16, "Labour", "Sociology"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 17, "Social Movements", "Sociology"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 18, "Social Problems", "Sociology"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 19, "Indian Physiography", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 20, "Indian Climate", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 21, "Indian Soils", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 22, "Indian Forests", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 23, "Indian Water Resources", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 24, "Indian Land Use and Agriculture", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 25, "Indian Minerals and Power Resources", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 26, "Indian Transport and Communication", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 27, "Indian Major Industries", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 28, "Natural Disasters", "Geography"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 29, "Economy and Development", "Economics"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 30, "Rural Development", "Economics"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 31, "Public Finance and Budget", "Economics"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 32, "Bank Operations", "Business Studies"),
        OfficialChapterSeed(SslcSubject.SOCIAL_SCIENCE, 33, "Entrepreneurship and Consumer Education", "Business Studies"),

        // 4. English (Second Language KTBS — 8 Prose + 7 Poetry)
        OfficialChapterSeed(SslcSubject.ENGLISH, 1, "A Hero", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 2, "There's a Girl by the Tracks!", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 3, "Gentleman of Rio en Medio", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 4, "Dr. B.R. Ambedkar", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 5, "The Concert", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 6, "The Discovery", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 7, "Colours of Silence", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 8, "Science and Hope of Survival", "Prose"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 9, "Quality of Mercy", "Poetry"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 10, "I am the Land", "Poetry"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 11, "The Song of India", "Poetry"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 12, "Jazz Poem Two", "Poetry"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 13, "Ballad of the Tempest", "Poetry"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 14, "The Blind Boy", "Poetry"),
        OfficialChapterSeed(SslcSubject.ENGLISH, 15, "Off to Outer Space Tomorrow Morning", "Poetry"),

        // 5. Kannada (Siri Kannada First Language — 8 Gadya + 8 Padya)
        OfficialChapterSeed(SslcSubject.KANNADA, 1, "ಯುದ್ಧ (Yuddha)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 2, "ಶಬರಿ (Shabari)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 3, "ಲಂಡನ್ ನಗರ (London Nagara)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 4, "ಭಾಗ್ಯಶಿಲ್ಪಿಗಳು (Bhagya Shilpigalu)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 5, "ಎದೆಗೆ ಬಿದ್ದ ಅಕ್ಷರ (Edege Bidda Akshara)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 6, "ವ್ಯಾಘ್ರ ಗೀತೆ (Vyaghra Geethe)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 7, "ವೃಕ್ಷ ಸಾಕ್ಷಿ (Vruksha Sakshi)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 8, "ಸುಕುಮಾರ ಸ್ವಾಮಿಯ ಕತೆ (Sukumara Swamiya Kate)", "ಗದ್ಯ ಭಾಗ (Prose)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 9, "ಸಂಕಲ್ಪ ಗೀತೆ (Sankalpa Geete)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 10, "ಹಕ್ಕಿ ಹಾರುತಿದೆ ನೋಡಿರಿ (Hakki Harutide Nodidira)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 11, "ಹಳಗಲಿ ಬೇಡರು (Halagali Bedaru)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 12, "ಕೌರವವೇಂದ್ರನ ಕೊಂದೆ ನೀನು (Kouravendrana Konde Neenu)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 13, "ಹಸಿರು (Hasuru)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 14, "ಚಲಮನೆ ಮೆರೆವೆಮ್ (Chalamane Merevem)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 15, "ವೀರ ಲವ (Veera Lava)", "ಪದ್ಯ ಭಾಗ (Poetry)"),
        OfficialChapterSeed(SslcSubject.KANNADA, 16, "ಕೆಮ್ಮನೆ ಮೀಸೆವೊತ್ತನೆ (Kemmane Meesevottane)", "ಪದ್ಯ ಭಾಗ (Poetry)"),

        // 6. Hindi (Vallari Third Language — 17 Main + 3 Poorak Vachan)
        OfficialChapterSeed(SslcSubject.HINDI, 1, "मातृभूमि (Matrubhumi)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 2, "कश्मीरी सेब (Kashmiri Seb)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 3, "गिल्लू (Gillu)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 4, "अभिनव मनुष्य (Abhinav Manushya)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 5, "मेरा बचपन (Mera Bachpan)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 6, "बसंत की सच्चाई (Basant ki Sachchai)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 7, "तुलसी के दोहे (Tulsi ke Dohe)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 8, "इंटरनेट क्रांति (Internet Kranti)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 9, "ईमानदारों के सम्मेलन में (Imandaron ke Sammelan Mein)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 10, "दुनिया में पहला मकान (Duniya Mein Pehla Makan)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 11, "समय की पहचान (Samay ki Pehchan)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 12, "रोबोट (Robot)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 13, "महिला की साहस गाथा (Mahila ki Sahas Gatha)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 14, "सूर-श्याम (Sur-Shyam)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 15, "कर्नाटक संपदा (Karnataka Sampada)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 16, "बाल-शक्ति (Bal-Shakti)", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 17, "कोशिश करनेवालों की कभी हार नहीं होती", "Gadhya & Kavya"),
        OfficialChapterSeed(SslcSubject.HINDI, 18, "शनिः सबसे सुन्दर ग्रह (Shani: Sabse Sundar Grah)", "Poorak Vachan"),
        OfficialChapterSeed(SslcSubject.HINDI, 19, "सत्य की महिमा (Satya ki Mahima)", "Poorak Vachan"),
        OfficialChapterSeed(SslcSubject.HINDI, 20, "नागरिक के कर्तव्य (Nagrik ke Kartavya)", "Poorak Vachan")
    )

    fun chaptersForSubject(subject: SslcSubject): List<OfficialChapterSeed> =
        verifiedChapters.filter { it.subject == subject }
}

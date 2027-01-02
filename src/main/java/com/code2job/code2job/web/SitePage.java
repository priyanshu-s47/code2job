package com.code2job.code2job.web;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every fixed page in one list. The menu, page titles, FAQs, structured data,
 * sitemap.xml and llms.txt are all made from it, so they cannot drift apart.
 * Language guides and mentor answers come from the files in resources/content.
 */
public record SitePage(String path, String template, String group, String menu, String title, String description, List<Faq> faqs) {

    public record Faq(String question, String answer) {
    }

    public static final String LEARN = "Learn";
    public static final String HIRED = "Get hired";
    public static final String QUICK = "Quick help";
    public static final List<String> GROUPS = List.of(LEARN, HIRED, QUICK);

    public static final List<SitePage> ALL = List.of(

            new SitePage("/", "index", "", "Home",
                    "Code2Job: learn coding, build your resume, get hired | Free",
                    "Learn to code with a patient tutor, understand your own code, make a resume in your own language and practise interviews. Free, no sign-up.",
                    List.of(
                            new Faq("Is Code2Job free?",
                                    "Yes. Every tool is free and you do not need an account. Everyone shares one AI limit, so at busy times you may have to wait a minute."),
                            new Faq("Can I write in my own language?",
                                    "Yes. Write your resume notes and your questions in Hindi, Tamil, Hinglish, Spanish or any language you think in. The resume comes out in English. Code explanations come in 17 languages."),
                            new Faq("I have never written code. Where do I start?",
                                    "Open \"Learn to code\" and answer three short questions. You get a language, a first lesson and a plan. The first program takes about five minutes."),
                            new Faq("Will the AI add things I never did?",
                                    "It is told to use only the facts you give it, and it asks you when something is missing. AI can still make mistakes, so read everything before you send it."),
                            new Faq("What happens to my information?",
                                    "We do not save it on our server. Your drafts and progress stay in your own browser. Text for the AI goes to an outside AI service, which may keep it under its own rules. We take emails, phone numbers and links out of resumes and notes first."),
                            new Faq("Does it work on a phone?",
                                    "Yes, every page does. For writing longer code or editing a resume on the page itself, a laptop is more comfortable."))),

            new SitePage("/learn", "learn", LEARN, "Learn to code",
                    "Learn to code from zero, free: where to start and what to do next",
                    "Not sure where to start with coding? Answer three questions and get a first language, a plan and lessons you can practise in the browser. Free for beginners.",
                    List.of(
                            new Faq("What is the easiest way to start learning to code?",
                                    "Choose one language, practise about 45 minutes a day, and write code from memory after each lesson. Most people find Python the easiest start."),
                            new Faq("Do the lessons need an AI?",
                                    "No. The lessons, hints, checks and explanations are ready before you come, and your code is really run. So they are fast, free and without a limit."),
                            new Faq("Do I need a powerful laptop?",
                                    "No. The lessons here run in a browser. Python, JavaScript and SQL even run on your own device, so nothing has to be installed."),
                            new Faq("How long until I can build something?",
                                    "With an hour a day, most beginners can build a small program they are proud of in about a month."),
                            new Faq("Do I need to be good at maths?",
                                    "No. Web, backend and mobile work need patience and clear thinking more than maths. Machine learning and graphics are the exceptions."),
                            new Faq("Should I pay for a course?",
                                    "Not at the beginning. Use free material until you know that you enjoy it and which direction you want. A course cannot practise for you."))),

            new SitePage("/dsa", "dsa", LEARN, "DSA",
                    "Learn DSA from zero in simple words, with practice | Code2Job",
                    "Data structures and algorithms in very simple words. Every topic has a moving picture and 15 problems: 5 easy, 5 medium, 5 hard. Free, runs in the browser.",
                    List.of(
                            new Faq("What is DSA?",
                                    "A data structure is a way to keep things, such as a list or a tree. An algorithm is a way to do something step by step, such as finding a name. DSA means choosing the right way to keep and the right way to do, so that a program stays fast."),
                            new Faq("What do I need to know before I start DSA?",
                                    "Variables, loops, if, lists and functions in one language. If you can write a loop that adds the numbers in a list, you are ready."),
                            new Faq("Which language is best for DSA?",
                                    "The one you know best. Python is the quickest to write, Java and C++ are common in interviews. Here you can practise in Python, Java, C++ and JavaScript."),
                            new Faq("How long does it take to learn DSA?",
                                    "With an hour a day, most beginners need about three to four months for all topics here. Two or three problems a day, understood well, beat ten copied ones."),
                            new Faq("What if I don't understand a topic?",
                                    "Ask in the box on that page, in your own language. Many answers are ready, and for the rest the AI tutor looks at the topic and your code."))),

            new SitePage("/tutor", "tutor", LEARN, "Code tutor",
                    "Free online code tutor and compiler for beginners | Code2Job",
                    "Practise Python, Java, JavaScript, C, C++ and SQL online. Run your code, get it checked, see errors in simple words and always know what to do next.",
                    List.of(
                            new Faq("Which languages can I run here?",
                                    "Python, JavaScript, Java, C, C++, SQL, TypeScript, C#, Go, Rust, PHP, Ruby, Swift, and HTML with CSS. All of them except HTML have a full course from zero with practice problems."),
                            new Faq("Where does my code run?",
                                    "Python, JavaScript, SQL and HTML run inside your own browser. Other languages are sent to Wandbox, a free public compiler, so do not put passwords or private code in them."),
                            new Faq("Why is the first Python run slow?",
                                    "Your browser downloads Python once, about 10 MB. After that it starts quickly."),
                            new Faq("Will the tutor write the answer for me?",
                                    "No. It explains the error or gives a hint, and you write the fix. That is the part that makes you better."),
                            new Faq("Is my progress saved?",
                                    "Yes, in this browser. If you clear your browser data or change device, you start again."))),

            new SitePage("/programs", "programs", LEARN, "Coding programs",
                    "Coding programs with output: Python, Java, JavaScript, C, C++",
                    "Prime number, palindrome, Fibonacci, patterns, sorting and more. Each program in five languages, explained step by step. Run it in the browser. Free.",
                    List.of(
                            new Faq("Which programs are asked most in interviews?",
                                    "Start with prime number, palindrome, Fibonacci, reverse a string, second largest number and star patterns. They test loops, conditions and clear thinking."),
                            new Faq("Should I learn these programs by heart?",
                                    "No. Understand the idea, close the page and write it from memory. In an interview they change one small thing, and then memory alone doesn't help."),
                            new Faq("Are the outputs real?",
                                    "Yes. We ran every program in every language, and you can press Run to see it yourself."))),

            new SitePage("/sanitizer", "sanitizer", LEARN, "Code checker",
                    "Free AI code checker: find bugs, exceptions and fixes | Code2Job",
                    "Paste your code and see what is inside it, which exceptions it can throw, and what to fix. Explained in Hindi, Tamil, Spanish and more. Try the fix yourself.",
                    List.of(
                            new Faq("Which programming languages does it understand?",
                                    "All common ones, including Java, Python, JavaScript, TypeScript, C, C++, C#, Go, PHP, Kotlin and SQL."),
                            new Faq("What is the difference between the code checker and the code tutor?",
                                    "The tutor teaches you step by step with small lessons. The checker reads code you already have and shows what it does, what can go wrong and how to improve it."),
                            new Faq("How do I find which exceptions my code can throw?",
                                    "Paste the code and open the Exceptions tab. It lists the exceptions your code throws, the ones it already handles, and the ones nothing handles yet, with the line and the input that triggers each one."),
                            new Faq("Why does it ask me to write the fix myself?",
                                    "You remember a fix you wrote much better than one you copied. You get hints when you are stuck, and you can open the improved code whenever you want."),
                            new Faq("Is it safe to paste my company's code?",
                                    "Do not paste code you are not allowed to share. The text goes to an outside AI service. We hide values that look like passwords and keys, but no filter catches everything."))),

            new SitePage("/roadmap", "roadmap", LEARN, "Learning plan",
                    "Free coding roadmap with a weekly study timetable | Code2Job",
                    "Tell us what you know and the job you want. Get a week-by-week plan, a study timetable that fits your days, and a calendar file you can add to your phone.",
                    List.of(
                            new Faq("How long does it take to become job-ready?",
                                    "It depends on where you start and how many hours you have. The plan tells you honestly if the time you chose looks too short."),
                            new Faq("How do I organise my study time?",
                                    "Press \"How should I study this?\". Choose your free days and a start time. You get a timetable with learning, practice, building and review, and you can add it to your calendar."),
                            new Faq("Should I learn everything in the job description?",
                                    "No. Learn the required skills that show up in most job posts for the role, and build something with them. Bonus skills can wait."),
                            new Faq("What if I miss a week?",
                                    "Continue where you stopped and move the plan by a week. Do not try to do two weeks in one, because you will remember neither."))),

            new SitePage("/resume", "resume", HIRED, "Resume",
                    "Free resume builder: write in any language, edit, download PDF",
                    "Write about yourself in your own language and get a clean English resume. Choose a template or make your own, edit it on the page, download PDF or Word.",
                    List.of(
                            new Faq("Can I write my details in Hindi or another language?",
                                    "Yes. Write in any language, even mixed. The resume is written in English, because most employers and job sites expect that."),
                            new Faq("How do I make my own template?",
                                    "Open the Design tab. Change the heading, colour, font, spacing and columns until you like it, then press \"Save as my template\". It appears next to our templates in this browser."),
                            new Faq("How do I make a resume with no work experience?",
                                    "Lead with projects, education and skills. College projects, internships, freelance work and volunteering all count. Say what you made, what you used and what came out of it."),
                            new Faq("Can job software (ATS) read these templates?",
                                    "All of them contain real text. One-column templates are read most reliably. Two-column templates look good for people, but some older systems mix up the columns."),
                            new Faq("What if one line moves to the next page?",
                                    "The PDF takes care of it. If only a few lines are left over, spacing and text size are adjusted slightly so they fit."),
                            new Faq("Can I edit the Word file after I download it?",
                                    "Yes. It uses normal headings, paragraphs and bullet lists, with no tables or text boxes, so you can edit it in Word, Google Docs or LibreOffice. To keep it that easy, the Word file always has one column. Download the PDF when you want the exact design."),
                            new Faq("Should a resume be one page or two?",
                                    "One page is right for students and most people with under five years of experience. Use two pages when you have more relevant work to show."))),

            new SitePage("/ats", "ats", HIRED, "ATS check",
                    "Free ATS resume checker: match your resume to a job | Code2Job",
                    "Compare your resume with a job description. See your keyword match score, which required skills are missing, and what to change before you apply. Free.",
                    List.of(
                            new Faq("What is an ATS?",
                                    "An applicant tracking system is the software companies use to collect applications. Recruiters search and filter in it, often by keywords from the job description."),
                            new Faq("How is the match score worked out?",
                                    "We list the keywords in the job description and look for each one in your resume. Required keywords count double. It is an estimate: every company sets up its own system differently."),
                            new Faq("What is a good ATS score?",
                                    "There is no official pass mark. Aim to cover the required keywords that are true for you. Do not add skills you do not have, because the interview will show it."),
                            new Faq("Should I change my resume for every job?",
                                    "Change the summary, the order of your skills and one or two bullets. Ten minutes is enough. Keep one full version and copy it for each job."),
                            new Faq("Why can the checker not read my PDF?",
                                    "It is probably a scan or an image. Job sites cannot read those either. Export the PDF again from Word or from our resume builder."))),

            new SitePage("/questions", "questions", HIRED, "Interview questions",
                    "Interview questions and answers: HR, Java, Python, SQL and more",
                    "Short, clear answers to real interview questions for freshers and working people. Practise one by one and mark what you know. No sign-up, no AI needed.",
                    List.of(
                            new Faq("How should I use these questions?",
                                    "Read the question, answer it aloud, and only then open the answer. Mark what you knew. Next day, practise only the ones you didn't."),
                            new Faq("How many questions are enough?",
                                    "Know the questions for your main language and the HR questions really well. Forty good answers help more than four hundred you have only read."),
                            new Faq("Can I use these answers word by word?",
                                    "Use the idea and add your own example. Interviewers hear the same internet answer many times a day, and a small story of your own stands out."),
                            new Faq("I am not from IT. Is there something for me?",
                                    "Yes. Start with \"HR and fresher\" and \"Customer support and BPO\". For any other job, the interview practice page asks questions made for your role."))),

            new SitePage("/cover-letter", "cover-letter", HIRED, "Cover letter",
                    "Free AI cover letter and recruiter email writer | Code2Job",
                    "Write a cover letter, recruiter email, LinkedIn message, referral request or follow-up that sounds like you. Based only on your real experience. Free, no sign-up.",
                    List.of(
                            new Faq("Do I still need a cover letter?",
                                    "If the application asks for one, yes. If it is optional, a short specific letter helps most when you are changing fields or have little experience."),
                            new Faq("How long should a message to a recruiter be?",
                                    "Under 120 words. Say which role, give one or two reasons you fit, and ask one clear question."),
                            new Faq("How do I ask for a referral?",
                                    "Ask someone who can judge your work, name the exact role, attach your resume, and make it easy for them to say no."),
                            new Faq("When should I follow up?",
                                    "About a week after you apply, and two to three days after an interview. One polite follow-up is enough."))),

            new SitePage("/profile", "profile", HIRED, "Job profiles",
                    "Profile writer for Naukri, LinkedIn, Indeed, GitHub and Upwork",
                    "Write your Naukri headline, LinkedIn About, Internshala answers, GitHub README or Upwork overview from your real background. With checklists. Free.",
                    List.of(
                            new Faq("Can I use the same text on every site?",
                                    "Better not. Naukri recruiters search by skills, LinkedIn shows two lines first, and on GitHub people look at projects. Write once about yourself, then get a version for each site."),
                            new Faq("What is a good resume headline for Naukri as a fresher?",
                                    "Your degree, your strongest skills and one proof. For example: B.Tech CSE 2026, Java and SQL, built a fee-tracking app used by my college office."),
                            new Faq("What should a student write in a LinkedIn headline?",
                                    "The role you want, your two or three strongest skills, and what you are building or studying now. 'Student at X University' alone does not help recruiters find you."),
                            new Faq("How do I answer 'Tell me about yourself'?",
                                    "In about a minute: what you do now, one thing you did that fits this job, and why you want this role. Leave out family details and your full history."),
                            new Faq("Do I need to post on LinkedIn to get a job?",
                                    "No. A complete profile and short personal messages help more. If you like writing, post what you built and what you learned."))),

            new SitePage("/interview", "interview", HIRED, "Interview practice",
                    "Free AI mock interview practice with feedback | Code2Job",
                    "Get interview questions for your role and level, type your answers, and see what worked and what to improve. Feedback in your own language. Free, no sign-up.",
                    List.of(
                            new Faq("How should I answer a question about a past situation?",
                                    "Use four parts: the situation, what you had to do, what you did, and what happened. Spend most of the time on what you did."),
                            new Faq("What if I do not know the answer in a technical interview?",
                                    "Say what you do know, think aloud, and explain how you would find out. That is better than guessing with confidence."),
                            new Faq("How do I practise if my English is weak?",
                                    "Write your answer in the simplest English you can and choose feedback in your own language. Read the stronger version aloud until it feels natural."),
                            new Faq("How many questions should I practise?",
                                    "Prepare five stories from your own work well. They answer most questions you will get, and that is better than reading a hundred sample answers."))),

            new SitePage("/letters", "letters", QUICK, "Ready letters",
                    "Ready letters and emails: resignation, leave, offers and more",
                    "Fill in a few blanks and get a finished letter: resignation, sick leave, internship, offer, experience letter. Copy it or download it for Word. Free, no AI.",
                    List.of(
                            new Faq("Do these letters use AI?",
                                    "No. They are written by us, and your details are put in by your own browser. Nothing you type here leaves your device."),
                            new Faq("Can I change the text?",
                                    "Yes. The finished letter is a normal text box. Change any word before you copy it or download it."),
                            new Faq("Should I send it as an email or a Word file?",
                                    "Email is fine for most offices. Use the Word file when the company, school or college asks for a signed letter."),
                            new Faq("What if I need a letter that isn't here?",
                                    "Use the cover letter page for letters to recruiters, or ask the mentor for any other one."))),

            new SitePage("/calculators", "calculators", QUICK, "Calculators",
                    "Salary, CGPA and career calculators for India | Code2Job",
                    "In-hand salary, CGPA to percentage, salary hike, attendance, last working day and total experience. Quick, clear and free. Nothing is sent or saved.",
                    List.of(
                            new Faq("Is what I type saved anywhere?",
                                    "No. Each calculator runs in your own browser. Nothing is sent to us."),
                            new Faq("Are the results exact?",
                                    "CGPA, hike, dates and attendance are exact for the rule you choose. Take-home pay is a close estimate, because each company builds its salary in its own way."))),

            new SitePage("/tracker", "tracker", QUICK, "Job tracker",
                    "Free job application tracker with follow-up reminders | Code2Job",
                    "Keep all your job applications in one list: where you applied, what happened, and who to write to today. Free, no sign-up, stays in your browser.",
                    List.of(
                            new Faq("Where is my list saved?",
                                    "In this browser on this device. Press \"Download as Excel file\" now and then to keep a copy."),
                            new Faq("When should I follow up?",
                                    "About a week after you apply. The list shows you which applications are ready for a reminder, with a message you can copy."),
                            new Faq("How many jobs should I apply to?",
                                    "Five good applications a day, with the resume adjusted a little each time, usually bring more replies than fifty fast ones."))),

            new SitePage("/mentor", "mentor", "", "Ask a mentor",
                    "Ask a coding and career mentor: free honest answers | Code2Job",
                    "How do I start coding? Which language first? Why does nobody reply to my applications? Honest answers with clear steps. Ask in any language. Free.",
                    List.of(
                            new Faq("Who answers my question?",
                                    "First we look through answers we wrote ourselves. If none fits, an AI mentor answers you directly. It is not a person, so check important decisions with someone who knows you."),
                            new Faq("Can I ask in Hindi, Tamil or Hinglish?",
                                    "Yes. Ask in the language you think in. The AI mentor answers in the same one. The answers we wrote are in English."),
                            new Faq("Are my questions saved?",
                                    "Not on our server. The conversation stays on the page until you close it. Questions to the AI go to an outside AI service, and we take out emails, phone numbers and links first.")))
    );

    /** One page for each calculator. They are linked from /calculators and are not in the menu. */
    public static final List<SitePage> CALCULATORS = List.of(

            new SitePage("/calculators/in-hand-salary", "calculator", "", "In-hand salary",
                    "In-hand salary calculator India 2026-27: CTC to take-home",
                    "Enter your CTC and see your monthly take-home pay after PF, professional tax and income tax in the new regime, for April 2026 to March 2027.",
                    List.of(
                            new Faq("What is the difference between CTC and in-hand salary?",
                                    "CTC is everything the company spends on you, including its PF share and gratuity. In-hand is what reaches your bank account after PF, tax and other deductions."),
                            new Faq("Up to what salary is there no income tax?",
                                    "In the new regime, a salaried person pays no income tax up to ₹12.75 lakh of yearly salary in 2026-27. That is ₹12 lakh of taxable income plus the standard deduction of ₹75,000."),
                            new Faq("How much PF is deducted?",
                                    "12% of basic pay. Since 17 September 2026 the limit for compulsory PF is ₹25,000 a month, so many companies deduct at most ₹3,000. Some deduct 12% of the full basic."),
                            new Faq("Why is my real salary slip different?",
                                    "Companies split the salary in different ways, and some include insurance, food cards or a bonus in the CTC. Ask HR for the salary breakup before you accept."))),

            new SitePage("/calculators/cgpa-to-percentage", "calculator", "", "CGPA to percentage",
                    "CGPA to percentage calculator with formula",
                    "Change CGPA to percentage with the rule of your board or university: CBSE 9.5, times 10, or minus 0.75. Also percentage to CGPA.",
                    List.of(
                            new Faq("How do I change CGPA to percentage?",
                                    "Many boards and colleges use CGPA × 9.5. Some universities use (CGPA − 0.75) × 10 or CGPA × 10. Your mark sheet or university website says which one is valid for you."),
                            new Faq("What is 8.5 CGPA in percentage?",
                                    "With × 9.5 it is 80.75%. With (CGPA − 0.75) × 10 it is 77.5%. With × 10 it is 85%."),
                            new Faq("What should I write on a resume?",
                                    "Write what is on your mark sheet, for example 8.2 CGPA. Change it to a percentage only if the form asks for it."))),

            new SitePage("/calculators/salary-hike", "calculator", "", "Salary hike",
                    "Salary hike calculator: new salary and percentage",
                    "Find your hike in percent, or your new salary after a hike. Also shows how much more you get each month.",
                    List.of(
                            new Faq("How do I calculate a salary hike?",
                                    "(New salary − old salary) ÷ old salary × 100. From ₹5 lakh to ₹6.5 lakh is a hike of 30%."),
                            new Faq("Should I compare CTC or in-hand pay?",
                                    "Compare both. A higher CTC with a large bonus or a second PF share can bring hardly more money each month."))),

            new SitePage("/calculators/notice-period", "calculator", "", "Last working day",
                    "Notice period calculator: find your last working day",
                    "Enter your resignation date and notice period and see your last working day, with leave or buyout days taken off.",
                    List.of(
                            new Faq("Does the notice period include weekends?",
                                    "Usually yes, because most contracts count calendar days. Read your appointment letter, because it decides."),
                            new Faq("Can I leave earlier?",
                                    "Ask. Many companies let you use leave days or pay for the remaining days. Get the agreed last day in writing."))),

            new SitePage("/calculators/experience", "calculator", "", "Total experience",
                    "Work experience calculator: years and months",
                    "Add the start and end date of each job and get your total work experience in years and months for forms and resumes.",
                    List.of(
                            new Faq("Should I count internships?",
                                    "Mention them separately. Many forms ask for full-time experience only."),
                            new Faq("How do I write experience in a form?",
                                    "2 years 6 months is usually written as 2.5 years. If the form has separate boxes, fill in years and months."))),

            new SitePage("/calculators/attendance", "calculator", "", "Attendance 75%",
                    "75% attendance calculator: how many classes can I miss?",
                    "Enter classes held and attended. See your percentage, how many classes you can miss, or how many you must attend to reach 75%.",
                    List.of(
                            new Faq("How many classes can I miss and stay above 75%?",
                                    "Enter your numbers and the calculator counts it for you. If you attended 60 of 70 classes, you can miss the next 10 and still be at 75%."),
                            new Faq("How is attendance calculated?",
                                    "Classes attended ÷ classes held × 100."))),

            new SitePage("/calculators/percentage", "calculator", "", "Marks percentage",
                    "Marks percentage calculator: from marks to percent",
                    "Enter your marks and the total and get your percentage at once. Also shows the marks you need for 60%, 75% and 90%.",
                    List.of(
                            new Faq("How do I calculate the percentage of my marks?",
                                    "Your marks ÷ total marks × 100. For 412 out of 500 that is 82.4%."),
                            new Faq("What is best of five?",
                                    "Some colleges count only your five best subjects. Add the marks of these five and divide by their total."))),

            new SitePage("/calculators/sgpa-to-cgpa", "calculator", "", "SGPA to CGPA",
                    "SGPA to CGPA calculator, with or without credits",
                    "Enter the SGPA of each semester and get your CGPA. Add the credits if your university counts them.",
                    List.of(
                            new Faq("What is the difference between SGPA and CGPA?",
                                    "SGPA is your result in one semester. CGPA is the result of all semesters together."),
                            new Faq("Do I need the credits?",
                                    "Only if the semesters have different credits. Your mark sheet shows them. If all are equal, the plain average is right."))),

            new SitePage("/calculators/age", "calculator", "", "Age on a date",
                    "Age calculator for exam and job forms: years, months, days",
                    "Enter your date of birth and the cut-off date of the form and see your exact age in years, months and days.",
                    List.of(
                            new Faq("Which date should I use for an exam form?",
                                    "The cut-off date in the official notice, for example 1 August. It is often not the day you fill in the form."),
                            new Faq("Which date of birth counts?",
                                    "The one on your class 10 certificate. Most exams and companies check that one."))),

            new SitePage("/calculators/gratuity", "calculator", "", "Gratuity",
                    "Gratuity calculator India: amount for your years of service",
                    "Enter your last basic pay and your years of service and see how much gratuity you get when you leave.",
                    List.of(
                            new Faq("After how many years do I get gratuity?",
                                    "Permanent employees need five years in the same company. Under the new labour codes, fixed-term employees can get it after one year."),
                            new Faq("Is gratuity part of my CTC?",
                                    "Often yes. Then the company counts it in the yearly amount, but you get it only when you leave.")))
    );

    static final Map<String, SitePage> BY_PATH = Stream.concat(ALL.stream(), CALCULATORS.stream()).collect(Collectors.toMap(SitePage::path, p -> p));
}

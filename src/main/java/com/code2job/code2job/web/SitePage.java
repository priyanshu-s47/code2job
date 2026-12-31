package com.code2job.code2job.web;

import java.util.List;

/**
 * Every public page in one list. The menu, page titles, FAQs, structured data,
 * sitemap.xml and llms.txt are all made from it, so they cannot drift apart.
 */
public record SitePage(String path, String template, String menu, String title, String description, List<Faq> faqs) {

    public record Faq(String question, String answer) {
    }

    public static final List<SitePage> ALL = List.of(

            new SitePage("/", "index", "Home",
                    "Code2Job: free AI resume builder, code tutor and ATS checker",
                    "Free career tools for students and working professionals. Turn rough notes into a resume, understand your code in your own language, check your ATS match and practise interviews.",
                    List.of(
                            new Faq("Is Code2Job free?",
                                    "Yes. Every tool is free and you do not need an account. Everyone shares one AI limit, so at busy times you may have to wait a minute."),
                            new Faq("Will the AI add things I never did?",
                                    "It is told to use only the facts you give it. It asks you questions when something is missing. AI can still make mistakes, so read everything before you send it."),
                            new Faq("What happens to my information?",
                                    "We do not store it. Your drafts are saved in your own browser. Your text goes to an outside AI service to get an answer, and that service may keep it under its own rules. We take emails, phone numbers and links out of resumes and notes first."),
                            new Faq("Which languages can it explain in?",
                                    "English, Hindi, Hinglish, Bengali, Marathi, Telugu, Tamil, Gujarati, Kannada, Malayalam, Punjabi, Urdu, Spanish, French, Portuguese, Arabic and Indonesian."))),

            new SitePage("/resume", "resume", "Resume",
                    "Free AI resume builder with PDF and Word download | Code2Job",
                    "Write about yourself in your own words and get a clean, ATS-friendly resume. Edit it live, pick a style, and download it as PDF or an editable Word file. Free, no sign-up.",
                    List.of(
                            new Faq("How do I make a resume with no work experience?",
                                    "Lead with projects, education and skills. College projects, internships, freelance work and volunteering all count. Say what you made, what you used and what came out of it."),
                            new Faq("Can I edit the Word file after I download it?",
                                    "Yes. It uses normal headings, paragraphs and bullet lists, with no tables or text boxes, so you can edit it in Word, Google Docs or LibreOffice."),
                            new Faq("Are these resume styles ATS-friendly?",
                                    "Yes. All three styles use one column, standard section names and real text, which is what applicant tracking systems read most reliably."),
                            new Faq("Should a resume be one page or two?",
                                    "One page is right for students and most people with under five years of experience. Use two pages when you have more relevant work to show."))),

            new SitePage("/sanitizer", "sanitizer", "Code tutor",
                    "Free AI code checker that teaches you: exceptions, bugs and fixes | Code2Job",
                    "Write or paste code and see what is inside it, which exceptions it can throw, and what to fix. Explained simply in Hindi, Tamil, Spanish and more. Try the fix yourself and get it checked.",
                    List.of(
                            new Faq("Which programming languages does it understand?",
                                    "All common ones, including Java, Python, JavaScript, TypeScript, C, C++, C#, Go, PHP, Kotlin and SQL."),
                            new Faq("How do I find which exceptions my code can throw?",
                                    "Paste the code and open the Exceptions tab. It lists the exceptions your code throws, the ones it already handles, and the ones nothing handles yet, with the line and the input that triggers each one."),
                            new Faq("Why does it ask me to write the fix myself?",
                                    "You remember a fix you wrote much better than one you copied. You get hints when you are stuck, and you can open the improved code whenever you want."),
                            new Faq("Is it safe to paste my company's code?",
                                    "Do not paste code you are not allowed to share. The text goes to an outside AI service. We hide values that look like passwords and keys, but no filter catches everything."))),

            new SitePage("/ats", "ats", "ATS check",
                    "Free ATS resume checker: match your resume to a job description | Code2Job",
                    "Compare your resume with a job description. See your keyword match score, which required skills are missing, and what to change before you apply. Free, no sign-up.",
                    List.of(
                            new Faq("What is an ATS?",
                                    "An applicant tracking system is the software companies use to collect applications. Recruiters search and filter in it, often by keywords from the job description."),
                            new Faq("How is the match score worked out?",
                                    "We list the keywords in the job description and look for each one in your resume. Required keywords count double. It is an estimate: every company sets up its own system differently."),
                            new Faq("What is a good ATS score?",
                                    "There is no official pass mark. Aim to cover the required keywords that are true for you. Do not add skills you do not have, because the interview will show it."),
                            new Faq("Why can the checker not read my PDF?",
                                    "It is probably a scan or an image. Job sites cannot read those either. Export the PDF again from Word or from our resume builder."))),

            new SitePage("/cover-letter", "cover-letter", "Letters",
                    "Free AI cover letter and recruiter email writer | Code2Job",
                    "Write a cover letter, recruiter email, LinkedIn message, referral request or follow-up that sounds like you. Based only on your real experience. Free, no sign-up.",
                    List.of(
                            new Faq("Do I still need a cover letter?",
                                    "If the application asks for one, yes. If it is optional, a short specific letter helps most when you are changing fields or have little experience."),
                            new Faq("How long should a message to a recruiter be?",
                                    "Under 120 words. Say which role, give one or two reasons you fit, and ask one clear question."),
                            new Faq("How do I ask for a referral?",
                                    "Ask someone who can judge your work, name the exact role, attach your resume, and make it easy for them to say no."))),

            new SitePage("/interview", "interview", "Interview",
                    "Free AI mock interview practice with feedback | Code2Job",
                    "Get interview questions for your role and level, type your answers, and see what worked and what to improve. Feedback in your own language. Free, no sign-up.",
                    List.of(
                            new Faq("How should I answer a question about a past situation?",
                                    "Use four parts: the situation, what you had to do, what you did, and what happened. Spend most of the time on what you did."),
                            new Faq("What if I do not know the answer in a technical interview?",
                                    "Say what you do know, think aloud, and explain how you would find out. That is better than guessing with confidence."),
                            new Faq("How do I practise if my English is weak?",
                                    "Write your answer in the simplest English you can and choose feedback in your own language. Read the stronger version aloud until it feels natural."))),

            new SitePage("/profile", "profile", "LinkedIn",
                    "Free LinkedIn headline, About and self-introduction writer | Code2Job",
                    "Get three LinkedIn headlines, an About section and a 60-second answer to 'Tell me about yourself', written from your real background. Free, no sign-up.",
                    List.of(
                            new Faq("What should a student write in a LinkedIn headline?",
                                    "The role you want, your two or three strongest skills, and what you are building or studying now. 'Student at X University' alone does not help recruiters find you."),
                            new Faq("How do I answer 'Tell me about yourself'?",
                                    "In about a minute: what you do now, one thing you did that fits this job, and why you want this role. Leave out family details and your full history."))),

            new SitePage("/roadmap", "roadmap", "Roadmap",
                    "Free skill gap check and weekly learning roadmap | Code2Job",
                    "Tell us what you know and the job you want. Get the skills you are missing and a week-by-week plan with something to build each week. Free, no sign-up.",
                    List.of(
                            new Faq("How long does it take to become job-ready?",
                                    "It depends on where you start and how many hours you have. The plan tells you honestly if the time you chose looks too short."),
                            new Faq("Should I learn everything in the job description?",
                                    "No. Learn the required skills that show up in most job posts for the role, and build something with them. Bonus skills can wait.")))
    );
}

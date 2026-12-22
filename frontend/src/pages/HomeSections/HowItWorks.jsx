/**
 * How It Works Section
 * Step-by-step guide to the core NutriMunch user workflow.
 */
import React from 'react';

/**
 * Shows how users can set up their profile, explore nutrition tools,
 * connect with a nutritionist, and track their progress.
 */
const HowItWorks = () => {
    const steps = [
        {
            num: '01',
            title: 'Set Up Your Profile',
            desc: 'Add your health details, goals, dietary preferences, and allergies to personalize your experience.',
            icon: 'person_edit'
        },
        {
            num: '02',
            title: 'Explore Nutrition Tools',
            desc: 'Generate a daily meal plan or analyze food and product barcodes with the AI tools.',
            icon: 'auto_awesome'
        },
        {
            num: '03',
            title: 'Connect with a Nutritionist',
            desc: 'Browse verified nutritionists and request a consultation for one-on-one support.',
            icon: 'support_agent'
        },
        {
            num: '04',
            title: 'Track Your Progress',
            desc: 'Log meals, water, and weight, then review your nutrition and health trends over time.',
            icon: 'monitoring'
        }
    ];

    return (
        <section className="relative z-20 mx-auto max-w-7xl px-4 pt-6 pb-16 sm:px-8 sm:pt-8 sm:pb-24">
            <div className="mb-10 max-w-4xl sm:mb-14">
                <h2 className="font-hero-display text-4xl font-bold leading-[1.08] tracking-tight text-slate-950 dark:text-white sm:text-5xl lg:text-6xl">
                    Build Healthier Habits
                    <span className="mt-1 block">
                        with <span className="text-emerald-700 dark:text-[#a5d391] italic">Personalized Nutrition</span>
                    </span>
                </h2>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
                {steps.map((step, idx) => (
                    <article
                        key={step.num}
                        className="group relative flex min-h-[270px] flex-col overflow-hidden rounded-[1.75rem] border border-slate-200/80 bg-white/80 p-6 shadow-[0_16px_38px_-28px_rgba(15,23,42,0.3)] backdrop-blur-sm transition-all duration-300 hover:-translate-y-1 hover:border-emerald-600/35 hover:bg-white hover:shadow-[0_24px_48px_-30px_rgba(16,120,75,0.3)] dark:border-white/10 dark:bg-[#0d121c]/75 dark:shadow-[0_18px_40px_-30px_rgba(0,0,0,0.9)] dark:hover:border-[#a5d391]/30 dark:hover:bg-[#0d121c] sm:p-7"
                    >
                        <div className="flex items-center justify-between">
                            <span className="font-hero-display text-4xl font-bold tracking-tight text-emerald-800/20 transition-colors group-hover:text-emerald-700/40 dark:text-[#a5d391]/20 dark:group-hover:text-[#a5d391]/45">
                                {step.num}
                            </span>
                            <div className="flex h-14 w-14 items-center justify-center rounded-2xl border border-emerald-700/10 bg-gradient-to-br from-emerald-50 to-sky-50 text-emerald-800 transition-transform duration-300 group-hover:rotate-[-4deg] group-hover:scale-105 dark:border-[#a5d391]/20 dark:from-[#a5d391]/15 dark:to-sky-400/10 dark:text-[#a5d391]">
                                <span className="material-symbols-outlined text-[28px]">{step.icon}</span>
                            </div>
                        </div>
                        <div className="my-6 h-px w-full bg-gradient-to-r from-emerald-700/20 via-slate-200 to-transparent dark:from-[#a5d391]/25 dark:via-white/10"></div>
                        <div className="mt-auto">
                            <span className="mb-2 block text-[10px] font-bold uppercase tracking-[0.18em] text-emerald-800/60 dark:text-[#a5d391]/60">
                                Step {String(idx + 1).padStart(2, '0')}
                            </span>
                            <h3 className="text-xl font-bold leading-snug text-slate-950 transition-colors group-hover:text-emerald-800 dark:text-white dark:group-hover:text-[#a5d391]">
                                {step.title}
                            </h3>
                            <p className="mt-2 text-sm leading-relaxed text-slate-600 dark:text-white/60">
                                {step.desc}
                            </p>
                        </div>
                    </article>
                ))}
            </div>
        </section>
    );
};

export default HowItWorks;

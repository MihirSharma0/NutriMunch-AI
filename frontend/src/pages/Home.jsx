/**
 * Home Landing Page
 * Displays the primary landing experience, including hero headline,
 * 3D interactive flip feature cards, services overview, client testimonials, and final CTA.
 */
import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useContext } from 'react';
import ServicesOverview from './HomeSections/ServicesOverview';
import { AuthContext } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import HowItWorks from './HomeSections/HowItWorks';
import FinalCTA from './HomeSections/FinalCTA';

/**
 * FlipFeatureCard Component
 * Interactive 3D flip card responding to left/right mouse clicks to reveal technical details.
 * 
 * @param {Object} props - Component properties
 * @param {React.ReactNode} props.children - Front face content
 * @param {React.ReactNode} props.backContent - Back face content
 */
const FlipFeatureCard = ({ children, backContent, wrapperClass, frontClass, backClass }) => {
    const [rotation, setRotation] = useState(0);

    const handleClick = (e) => {
        // Prevent flipping when interacting with links, buttons, or inputs
        if (e.target.closest('button, a, input, select, textarea')) {
            return;
        }

        const rect = e.currentTarget.getBoundingClientRect();
        const clickX = e.clientX - rect.left;
        const isLeftClick = clickX < rect.width / 2;

        if (isLeftClick) {
            setRotation(prev => prev - 180);
        } else {
            setRotation(prev => prev + 180);
        }
    };

    const normalized = ((rotation % 360) + 360) % 360;
    const isBackShowing = normalized === 180;

    return (
        <div
            className={`relative cursor-pointer group [perspective:1500px] transition-transform duration-500 hover:-translate-y-3 ${wrapperClass}`}
            onClick={handleClick}
        >
            <div
                className="w-full h-full duration-700 ease-[cubic-bezier(0.23,1,0.32,1)] [transform-style:preserve-3d] transition-transform will-change-transform"
                style={{
                    transform: `rotateY(${rotation}deg)`,
                    WebkitTransformStyle: 'preserve-3d',
                    transformStyle: 'preserve-3d'
                }}
            >
                {/* Front */}
                <div
                    className={`absolute inset-0 w-full h-full flex flex-col group-hover:shadow-2xl transition-shadow duration-500 ${frontClass}`}
                    style={{
                        backfaceVisibility: 'hidden',
                        WebkitBackfaceVisibility: 'hidden',
                        transform: 'rotateY(0deg)',
                        WebkitTransform: 'rotateY(0deg)',
                        opacity: isBackShowing ? 0 : 1,
                        visibility: isBackShowing ? 'hidden' : 'visible',
                        pointerEvents: isBackShowing ? 'none' : 'auto',
                        transition: 'opacity 0.25s ease, visibility 0.25s ease'
                    }}
                >
                    {children}
                </div>

                {/* Back */}
                <div
                    className={`absolute inset-0 w-full h-full flex flex-col justify-center items-center text-center p-6 sm:p-10 md:p-14 rounded-[2.5rem] group-hover:shadow-2xl transition-shadow duration-500 ${backClass}`}
                    style={{
                        backfaceVisibility: 'hidden',
                        WebkitBackfaceVisibility: 'hidden',
                        transform: 'rotateY(180deg)',
                        WebkitTransform: 'rotateY(180deg)',
                        opacity: isBackShowing ? 1 : 0,
                        visibility: isBackShowing ? 'visible' : 'hidden',
                        pointerEvents: isBackShowing ? 'auto' : 'none',
                        transition: 'opacity 0.25s ease, visibility 0.25s ease'
                    }}
                >
                    {backContent}
                </div>
            </div>
        </div>
    );
};

/**
 * Home Component
 * Root landing page presenting hero callouts, platform capabilities, and conversion pathways.
 */

const Home = () => {
    const navigate = useNavigate();
    const { user } = useContext(AuthContext);
    const { isDark } = useTheme();
    const role = String(user?.role || '').toUpperCase().replace('ROLE_', '');
    const isStaffHome = role === 'ADMIN' || role === 'NUTRITIONIST';
    const roleContent = role === 'ADMIN'
        ? {
            eyebrow: 'Administration workspace',
            title: 'Run the nutrition platform with clarity.',
            description: 'Monitor users, diet plans, consultations, payments, and platform operations from one controlled workspace.',
            action: 'Open Admin Dashboard',
            path: '/dashboard/admin',
            icon: 'admin_panel_settings'
        }
        : role === 'NUTRITIONIST'
            ? {
                eyebrow: 'Clinical workspace',
                title: 'Deliver better nutrition care.',
                description: 'Review your patient roster, manage consultations, formulate diet protocols, and monitor clinical progress.',
                action: 'Open Clinical Dashboard',
                path: '/dashboard/nutritionist',
                icon: 'clinical_notes'
            }
            : {
                eyebrow: 'Personal nutrition workspace',
                title: 'Make every meal move you forward.',
                description: 'Generate personalized meal plans, track your targets, analyze food, and get guidance that adapts to your goals.',
                action: 'Start Your Plan',
                path: '/ai-diet',
                icon: 'restaurant_menu'
            };
    const blockShadow = Array.from({ length: 25 }).map((_, i) => {
        const x = i * 0.8;
        const y = i * 0.5;
        const colorVal = Math.floor(120 - (120 / 25) * i);
        const hex = colorVal.toString(16).padStart(2, '0');
        // Add a subtle whitish edge to the extrusion by making an early layer light
        if (i === 1) return `${x}px ${y}px 0 rgba(255,255,255,0.3)`;
        return `${x}px ${y}px 0 #${hex}${hex}${hex}`;
    }).join(', ') + ', 20px 12px 50px rgba(0,0,0,0.9)';

    const lightBlockShadow = Array.from({ length: 20 }).map((_, i) => {
        const x = i * 0.8;
        const y = i * 0.5;
        const alpha = (0.22 - (0.22 / 20) * i).toFixed(3);
        return `${x}px ${y}px 0 rgba(100, 116, 139, ${alpha})`;
    }).join(', ') + ', 15px 10px 30px rgba(100, 116, 139, 0.25)';

    return (
        <div className="relative flex flex-col w-full">
            {/* Main Hero Container */}
            <div className="w-full flex-grow relative z-10 flex flex-col justify-between pt-4">

                {/* Top Section - Huge Typography */}
                <div className="relative mb-12 md:mb-16">
                    <h1
                        className={`font-hero-display text-[3rem] sm:text-[4.5rem] md:text-[10rem] lg:text-[12rem] leading-none font-bold tracking-tighter relative z-20 transition-colors duration-300 ${
                            isDark ? 'text-white' : 'text-slate-900'
                        }`}
                        style={{ textShadow: isDark ? blockShadow : lightBlockShadow }}
                    >
                        Nutrition
                    </h1>
                </div>

                {/* Bottom Info Grid */}
                <div className={`grid grid-cols-12 gap-6 sm:gap-8 md:gap-12 items-end ${isStaffHome ? 'mb-40 md:mb-56' : 'mb-12 md:mb-20'}`}>

                    {/* Left: Avatars */}
                    <div className="col-span-12 md:col-span-3 space-y-4">
                        <div className="flex -space-x-4">
                            <div className="w-12 h-12 rounded-full border-2 border-[#080b12] overflow-hidden shadow-lg relative z-30">
                                <img src="/miniAvatar-1.png" alt="User" className="w-full h-full object-cover" onError={(e) => { if (!e.currentTarget.src.endsWith('/pending_avatar.png')) e.currentTarget.src = '/pending_avatar.png'; }} />
                            </div>
                            <div className="w-12 h-12 rounded-full border-2 border-[#080b12] overflow-hidden shadow-lg relative z-20">
                                <img src="/miniAvatar-2.png" alt="User" className="w-full h-full object-cover" onError={(e) => { if (!e.currentTarget.src.endsWith('/pending_avatar.png')) e.currentTarget.src = '/pending_avatar.png'; }} />
                            </div>
                            <div className="w-12 h-12 rounded-full border-2 border-[#080b12] overflow-hidden shadow-lg relative z-10">
                                <img src="/miniAvatar-3.png" alt="User" className="w-full h-full object-cover" onError={(e) => { if (!e.currentTarget.src.endsWith('/pending_avatar.png')) e.currentTarget.src = '/pending_avatar.png'; }} />
                            </div>
                        </div>
                        <div>
                            <div className="text-emerald-700 dark:text-[#a5d391] text-[10px] font-black tracking-[0.2em] flex items-center gap-2 uppercase mb-1 drop-shadow-[0_0_4px_rgba(165,211,145,0.3)]">
                                <span className="w-1.5 h-1.5 bg-emerald-600 dark:bg-[#a5d391] rounded-full animate-pulse"></span>
                                Precision Health
                            </div>
                            <div className="text-slate-600 dark:text-white/40 text-sm font-medium tracking-wide">Real-time AI Adaptation</div>
                        </div>
                    </div>

                    {/* Center: Description */}
                    <div className="col-span-12 md:col-span-5 md:ml-8">
                        <p className="text-slate-600 dark:text-white/60 text-base md:text-lg leading-relaxed font-light text-center md:text-left">
                            <span className="text-emerald-700 dark:text-[#a5d391] text-xs font-bold uppercase tracking-widest block mb-3">{roleContent.eyebrow}</span>
                            {roleContent.description}
                        </p>
                    </div>

                    {/* Right: UI Card & Text */}
                    <div
                        onClick={() => navigate(roleContent.path)}
                        className="col-span-12 md:col-span-4 flex items-center gap-6 justify-start md:justify-end cursor-pointer group hover:opacity-90 transition-all"
                    >
                        <div className="w-20 h-20 bg-slate-100 dark:bg-white/5 border border-slate-300 dark:border-white/10 rounded-2xl overflow-hidden relative shadow-md dark:shadow-2xl shrink-0 backdrop-blur-xl group-hover:border-emerald-600 dark:group-hover:border-[#a5d391]/50 group-hover:shadow-[0_0_20px_rgba(165,211,145,0.2)] transition-all">
                            <img src="/role-card.png" alt="UI" className="w-full h-full object-cover opacity-60 group-hover:scale-110 transition-transform duration-700"/>
                            <div className="absolute inset-0 flex items-center justify-center">
                                <span className="material-symbols-outlined text-slate-800 dark:text-white text-2xl drop-shadow-[0_0_12px_rgba(255,255,255,0.7)] group-hover:text-emerald-700 dark:group-hover:text-[#a5d391] transition-all">{roleContent.icon}</span>
                            </div>
                        </div>
                        <div className="text-slate-800 dark:text-white text-[15px] leading-snug group-hover:text-emerald-700 dark:group-hover:text-[#a5d391] transition-colors">
                            {roleContent.action} <strong className="font-semibold text-slate-900 dark:text-white group-hover:text-emerald-700 dark:group-hover:text-[#a5d391]">➔</strong>
                        </div>
                    </div>

                </div>
            </div>



            {/* Below sections */}
            <div className="relative bg-transparent w-full z-20">
                {isStaffHome ? (
                    <section className="max-w-7xl mx-auto px-4 sm:px-8 -mt-24 md:-mt-36 relative z-20">
                        <div className="rounded-[2.5rem] bg-white border border-slate-200 shadow-xl dark:border-[#a5d391]/20 dark:bg-[#0d121c] p-8 sm:p-12 dark:shadow-2xl transition-colors">
                            <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-8">
                                <div className="max-w-2xl">
                                    <span className="text-emerald-700 dark:text-[#a5d391] text-xs font-bold uppercase tracking-widest">{roleContent.eyebrow}</span>
                                    <h2 className="font-hero-display text-3xl sm:text-5xl font-bold text-slate-900 dark:text-white mt-4 mb-4">{roleContent.title}</h2>
                                    <p className="text-slate-600 dark:text-white/60 text-base leading-relaxed">{roleContent.description}</p>
                                </div>
                                <button
                                    onClick={() => navigate(roleContent.path)}
                                    className="shrink-0 bg-emerald-600 hover:bg-emerald-700 text-white dark:bg-[#a5d391] dark:text-black px-6 py-4 rounded-full font-bold flex items-center gap-2 dark:hover:bg-white transition-colors cursor-pointer"
                                >
                                    <span className="material-symbols-outlined">{roleContent.icon}</span>
                                    {roleContent.action}
                                </button>
                            </div>
                        </div>
                    </section>
                ) : (
                /* Bento Grid Insights */
                <section className="pt-8 sm:pt-12 pb-6 sm:pb-8 max-w-7xl mx-auto px-4 sm:px-8 relative z-20">
                    <div className="grid grid-cols-1 md:grid-cols-12 gap-6">

                        {/* Card 1: AI Food Calorie & Nutrient Scanner */}
                        <FlipFeatureCard
                            wrapperClass="md:col-span-7 min-h-[480px]"
                            frontClass="bg-white rounded-[2.5rem] p-10 md:p-14 shadow-xl justify-between shadow-[#4a6741]/10 border border-transparent hover:border-[#4a6741]/20 dark:bg-[#0b121f] dark:text-white dark:border-transparent dark:shadow-xl dark:shadow-[#a5d391]/10 transition-colors"
                            backClass="bg-white shadow-xl shadow-[#4a6741]/10 border border-gray-100 dark:bg-[#0b121f] dark:text-white dark:border-white/5 transition-colors"
                            backContent={
                                <>
                                    <span className="material-symbols-outlined text-[#4a6741] dark:text-[#a5d391] text-5xl mb-6">document_scanner</span>
                                    <h3 className="font-hero-display text-3xl font-bold text-[#111827] dark:text-white mb-4">Instant Image Recognition</h3>
                                    <p className="text-gray-600 dark:text-white/60 text-lg leading-relaxed max-w-md mx-auto">Upload or snap a food photo to automatically estimate calorie counts, protein, carbohydrates, and fats with instant nutrition breakdown.</p>
                                    <Link
                                        to="/ai-image"
                                        onClick={(e) => e.stopPropagation()}
                                        className="mt-6 inline-flex items-center gap-2 bg-[#4a6741] hover:bg-[#395232] text-white dark:bg-[#a5d391] dark:text-black dark:hover:bg-white font-extrabold text-xs uppercase tracking-wider px-6 py-2.5 rounded-full transition-all shadow-[0_4px_16px_rgba(74,103,65,0.25)] hover:scale-105 cursor-pointer"
                                    >
                                        <span>Explore AI Food Analyzer</span>
                                        <span className="material-symbols-outlined text-sm">arrow_forward</span>
                                    </Link>
                                    <div className="mt-6 flex items-center gap-2 text-slate-400 dark:text-white/40 text-sm font-bold uppercase tracking-widest">
                                        <span className="material-symbols-outlined text-sm">autorenew</span> Flip Back
                                    </div>
                                </>
                            }
                        >
                            <div>
                                <div className="flex items-center gap-3 mb-8 transform group-hover:translate-x-2 transition-transform duration-500">
                                    <span className="w-8 h-px bg-[#4a6741] dark:bg-[#a5d391] group-hover:w-12 transition-all duration-500"></span>
                                    <span className="text-[10px] tracking-widest text-[#4a6741] dark:text-[#a5d391] font-bold uppercase">AI Food Calorie Scanner</span>
                                </div>
                                <h3 className="font-hero-display text-[2rem] sm:text-[2.75rem] md:text-[3.5rem] leading-[1.05] text-[#111827] dark:text-white tracking-tight font-bold pr-0 sm:pr-8">
                                    Snap a photo for <span className="text-[#4a6741] dark:text-[#a5d391] italic">instant macro</span><br/>& calorie detection.
                                </h3>
                            </div>
                            <button
                                onClick={(e) => { e.stopPropagation(); navigate('/ai-image'); }}
                                className="flex items-center gap-3 mt-16 cursor-pointer group/btn"
                            >
                                <span className="font-bold text-lg text-[#111827] dark:text-white group-hover/btn:text-[#4a6741] dark:group-hover/btn:text-[#a5d391] transition-colors">Explore AI Food Analyzer</span>
                                <span className="material-symbols-outlined text-[#4a6741] dark:text-[#a5d391] transition-transform duration-500 group-hover/btn:translate-x-4">arrow_forward</span>
                            </button>
                        </FlipFeatureCard>

                        {/* Card 2: AI Diet & Recipe Generator */}
                        <FlipFeatureCard
                            wrapperClass="md:col-span-5 min-h-[480px]"
                            frontClass="home-ai-diet-card bg-white border border-slate-200/90 shadow-xl dark:bg-[#0b121f] dark:text-white dark:border-transparent dark:shadow-xl dark:shadow-[#a3e635]/10 rounded-[2.5rem] overflow-hidden hover:border-emerald-500/40 dark:hover:border-[#a3e635]/20 flex flex-col justify-between transition-colors"
                            backClass="bg-white border border-slate-200 shadow-xl dark:bg-[#0b121f] dark:text-white dark:border-white/5"
                            backContent={
                                <>
                                    <span className="material-symbols-outlined text-emerald-700 dark:text-[#a3e635] text-5xl mb-6">restaurant_menu</span>
                                    <h3 className="font-hero-display text-3xl font-bold text-slate-900 dark:text-white mb-4">Custom Meal Planning</h3>
                                    <p className="text-slate-600 dark:text-white/60 text-lg leading-relaxed max-w-sm mx-auto">Generate weekly meal plans, customized recipes, and grocery lists based on your specific health targets, budget, and food allergies.</p>
                                    <button
                                        onClick={(e) => { e.stopPropagation(); navigate('/ai-diet'); }}
                                        className="mt-6 inline-flex items-center gap-2 bg-emerald-600 hover:bg-emerald-700 text-white dark:bg-[#a3e635] dark:hover:bg-white dark:text-black font-extrabold text-xs uppercase tracking-wider px-6 py-2.5 rounded-full transition-all shadow-md shadow-emerald-600/20 dark:shadow-[0_0_20px_rgba(163,230,53,0.3)] cursor-pointer"
                                    >
                                        <span>Launch AI Diet Generator</span>
                                        <span className="material-symbols-outlined text-sm">arrow_forward</span>
                                    </button>
                                    <div className="mt-6 flex items-center gap-2 text-slate-400 dark:text-white/40 text-sm font-bold uppercase tracking-widest">
                                        <span className="material-symbols-outlined text-sm">autorenew</span> Flip Back
                                    </div>
                                </>
                            }
                        >
                            <div className="p-8 sm:p-10 md:p-12 relative z-20 pb-0">
                                <Link
                                    to="/ai-diet"
                                    onClick={(e) => e.stopPropagation()}
                                    className="text-[10px] tracking-widest text-emerald-700 dark:text-[#a3e635] hover:text-emerald-800 dark:hover:text-white font-bold uppercase mb-3 inline-flex items-center gap-1.5 transform group-hover:translate-x-2 transition-transform duration-500"
                                >
                                    <span>AI DIET PLANNER</span>
                                    <span className="material-symbols-outlined text-xs">open_in_new</span>
                                </Link>
                                <h3
                                    onClick={(e) => { e.stopPropagation(); navigate('/ai-diet'); }}
                                    className="font-hero-display text-3xl sm:text-4xl md:text-[2.25rem] font-bold tracking-tight leading-[1.1] text-slate-900 dark:text-white cursor-pointer hover:text-emerald-600 dark:hover:text-[#a3e635] transition-colors"
                                >
                                    Precision-tailored<br/>weekly meal plans.
                                </h3>
                                <div className="mt-5">
                                    <button
                                        onClick={(e) => { e.stopPropagation(); navigate('/ai-diet'); }}
                                        className="inline-flex items-center gap-2 bg-emerald-600 hover:bg-emerald-700 text-white dark:bg-[#a3e635] dark:hover:bg-white dark:text-black font-extrabold text-xs uppercase tracking-wider px-5 py-2.5 rounded-full transition-all duration-300 shadow-md shadow-emerald-600/20 dark:shadow-[0_0_20px_rgba(163,230,53,0.35)] hover:scale-105 cursor-pointer"
                                    >
                                        <span>Explore AI Diet Planner</span>
                                        <span className="material-symbols-outlined text-sm font-bold">arrow_forward</span>
                                    </button>
                                </div>
                            </div>

                            {/* Image container strictly below the text */}
                            <div className="home-ai-diet-image relative w-full h-44 sm:h-52 overflow-hidden mt-6 z-10">
                                <div className="absolute inset-0 bg-gradient-to-t from-transparent via-white/20 to-white dark:from-transparent dark:via-[#0b121f]/20 dark:to-[#0b121f] z-10 pointer-events-none"></div>
                                <img
                                    className="w-full h-full object-cover object-center opacity-90 group-hover:opacity-100 group-hover:scale-105 transition-all duration-700 ease-out"
                                    src="/meal-plate.png"
                                    alt="Healthy meal plan plate"
                                    onError={(e) => {
                                        e.target.onerror = null;
                                        if (document.documentElement.classList.contains('light')) {
                                            e.target.style.display = 'none';
                                        } else {
                                            e.target.src = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=800&q=80&fit=crop";
                                        }
                                    }}
                                />
                            </div>
                        </FlipFeatureCard>
                    </div>
                </section>
                )}

                {/* Appended New Sections */}
                <div className="w-full bg-transparent text-slate-900 dark:text-white pt-0 pb-0">
                    <ServicesOverview />
                </div>
                {!isStaffHome && (
                    <>
                        <div className="mx-auto max-w-7xl px-4 sm:px-8" aria-hidden="true">
                            <div className="h-px bg-gradient-to-r from-transparent via-slate-700/70 to-transparent dark:via-slate-300/35"></div>
                        </div>
                        <div className="w-full bg-transparent text-slate-900 dark:text-white pt-6 pb-16 transition-colors">
                            <HowItWorks />
                        </div>
                    </>
                )}

                <div className="w-full bg-transparent text-slate-900 dark:text-white">
                    <FinalCTA />
                </div>
            </div>
        </div>
    );
};

export default Home;

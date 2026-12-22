/**
 * Final Call To Action (CTA) Section
 * Dynamic closing banner rendering context-aware prompts depending on authenticated role.
 */
import React, { useContext } from 'react';
import { Link } from 'react-router-dom';
import { AuthContext } from '../../context/AuthContext';

/**
 * FinalCTA Component
 * Renders role-tailored callout cards guiding users to sign up, manage clients, or review telemetry.
 */
const FinalCTA = () => {
    const { user } = useContext(AuthContext);
    const role = String(user?.role || '').toUpperCase().replace('ROLE_', '');
    const isAdmin = role === 'ADMIN';
    const isNutritionist = role === 'NUTRITIONIST';
    const ctaContent = isAdmin
        ? {
            title: <>Platform Administration <br className="hidden md:block"/>& Controls</>,
            description: 'Manage users, diet plans, payments, and platform operations from the administrative control center.',
            path: '/dashboard/admin',
            label: 'Open Admin Dashboard'
        }
        : isNutritionist
            ? {
                title: <>Clinical Operations <br className="hidden md:block"/>& Schedule</>,
                description: 'Review your patient appointments, manage consultation availability, and keep your clinical workflow organized.',
                path: '/dashboard/nutritionist/schedule',
                label: 'Open Clinical Schedule'
            }
            : {
                title: <>Clinical Schedule <br className="hidden md:block"/>& Bookings</>,
                description: 'Book and manage clinical nutrition consultations with qualified nutritionists through one secure, organized schedule.',
                path: '/dashboard/user/appointments',
                label: 'Open User Appointments'
            };

    return (
        <section className="py-6 relative z-20">
            <div className="max-w-6xl mx-auto px-4 sm:px-8">
                <div className="bg-gradient-to-r from-primary to-primary-container rounded-[3rem] px-6 py-6 sm:px-10 sm:py-8 md:px-20 md:py-12 text-center relative overflow-hidden shadow-2xl shadow-primary/20">
                    <div className="absolute inset-0 bg-[url('/meal-plate.png')] bg-cover bg-center opacity-10 mix-blend-overlay pointer-events-none"></div>

                    <div className="relative z-10">
                        <h2 className="font-hero-display text-4xl md:text-6xl font-black text-[#080b12] mb-4 tracking-tight">
                            {ctaContent.title}
                        </h2>
                        <p className="text-[#080b12]/80 font-medium text-lg md:text-xl max-w-2xl mx-auto mb-6">
                            {ctaContent.description}
                        </p>

                        <div className="flex justify-center items-center">
                            <Link
                                to={ctaContent.path}
                                className="home-final-cta-button bg-[#080b12] !text-white px-10 py-5 rounded-full font-bold text-lg hover:scale-105 transition-transform shadow-xl flex items-center gap-3 cursor-pointer"
                            >
                                <span className="home-final-cta-button-label !text-white">{ctaContent.label}</span>
                                <span className="home-final-cta-button-icon material-symbols-outlined !text-[#a5d391] text-xl">arrow_forward</span>
                            </Link>
                        </div>
                    </div>
                </div>
            </div>
        </section>
    );
};

export default FinalCTA;

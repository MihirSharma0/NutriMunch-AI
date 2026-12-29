/**
 * Global Navigation Header Component
 * Provides responsive multi-tier navigation menus, role-specific submenus (Admin, Nutritionist, User),
 * real-time notification drop-down alerts, unread chat indicators, and mobile drawer toggling.
 */
import React, { useContext, useState, useEffect, useRef } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { AuthContext } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import api from '../api/axios';

/**
 * Builds role-specific navigation menu structures and dropdown submenus based on the authenticated user.
 * 
 * @param {Object|null} user - Current user object containing role
 * @returns {Array<Object>} List of top-level navigation items and child submenus
 */
export const getNavItemsForRole = (user) => {
    const aiSubMenu = [
        { label: 'AI Diet Generator', path: '/ai-diet', icon: 'magic_button', desc: 'Generate instant macro-balanced meal plans' },
        { label: 'AI Food Analyzer', path: '/ai-image', icon: 'center_focus_strong', desc: 'Scan food photos for calories & macro breakdown' },
        { label: 'Smart Hydration & Progress', path: '/progress', icon: 'monitoring', desc: 'Real-time fluid tracking & weight targets' },
        { label: 'Personal Diet Plans', path: '/diet-plans', icon: 'restaurant_menu', desc: 'Library of active weekly meal plan regimens' },
        { label: 'Consultations & Bookings', path: '/appointments', icon: 'calendar_month', desc: 'Schedule certified nutritionist sessions' },
        { label: 'Health Reports', path: '/reports', icon: 'lab_profile', desc: 'Export clinical biometrics & progress cards' }
    ];

    if (!user) {
        return [
            { label: 'Home', path: '/' },
            { label: 'Platform Roles', path: '/user-roles' },
            { label: 'AI Suite & Features', subMenu: aiSubMenu },
            { label: 'Testimonials', path: '/testimonials' },
            { label: 'Contact', path: '/contact' }
        ];
    }

    const userManagementSubMenu = [
        { label: 'User Directory & Roles', path: '/dashboard/admin/users', icon: 'manage_accounts', desc: 'Search by Name/Email, OTP status, role updates' },
        { label: 'Nutritionist Verification', path: '/dashboard/admin/nutritionists', icon: 'badge', desc: 'Approve or suspend nutritionist applications' }
    ];

    const systemCoreSubMenu = [
        { label: 'System Core', path: '/dashboard/admin', icon: 'dashboard', desc: 'Master system controls, credentials & live telemetry' },
        { label: 'Diet Plans Management', path: '/dashboard/admin/diet-plans', icon: 'menu_book', desc: 'Audit, inspect, promote, and purge diet plans registry' },
        { label: 'Payments', path: '/dashboard/admin/payments', icon: 'payments', desc: 'Platform credit allocations, wallet transactions & audit ledger' },
        { label: 'Appointment Refunds', path: '/dashboard/admin/appointment-refunds', icon: 'currency_exchange', desc: 'Review appointments and issue authorized post-confirmation refunds' },
        { label: 'SQL Console', path: '/dashboard/admin/sql', icon: 'terminal', desc: 'Raw database query console & table inspection' }
    ];

    const nutritionistScheduleSubMenu = [
        { label: 'Schedule', path: '/dashboard/nutritionist/schedule', icon: 'calendar_month', desc: 'Manage consultation calendar & slots' },
        { label: 'Consultation History', path: '/dashboard/nutritionist/schedule#consultation-history', icon: 'history', desc: 'Completed, cancelled & declined sessions with patients' }
    ];

    const dietProgressSubMenu = [
        { label: 'Progress Tracking', path: '/progress', icon: 'monitoring', desc: 'Real-time hydration, logs & weight targets' },
        { label: 'Diet Plans', path: '/diet-plans', icon: 'restaurant_menu', desc: 'Active meal routines & nutritional regimens' },
        { label: 'Health Reports', path: '/reports', icon: 'lab_profile', desc: 'Export clinical biometrics & progress cards' }
    ];

    const consultationSubMenu = [
        { label: 'Appointments', path: '/appointments', icon: 'calendar_month', desc: 'Schedule & review 1-on-1 sessions with nutritionists' },
        { label: 'Consultation History', path: '/appointments#consultation-history', icon: 'history', desc: 'Past, completed & cancelled consultations' },
        { label: 'Transactions', path: '/transactions', icon: 'receipt_long', desc: 'Wallet balance, payment history & escrow audit' }
    ];

    const userAiSubMenu = [
        { label: 'AI Diet Generator', path: '/ai-diet', icon: 'magic_button', desc: 'Generate instant macro-balanced meal plans' },
        { label: 'AI Food Analyzer', path: '/ai-image', icon: 'center_focus_strong', desc: 'Scan food photos for calories & macro breakdown' }
    ];

    const nutritionistPlatformSubMenu = [
        { label: 'Clinical Command Core', path: '/dashboard/nutritionist', icon: 'dashboard', desc: 'Real-time patient monitoring & algorithmic oversight' },
        { label: 'AI Diet Generator', path: '/ai-diet', icon: 'magic_button', desc: 'Generate instant macro-balanced meal plans' },
        { label: 'AI Food Analyzer', path: '/ai-image', icon: 'center_focus_strong', desc: 'Scan food photos for calories & macro breakdown' }
    ];

    const rawRole = user.role ? String(user.role).toUpperCase().replace('ROLE_', '') : 'USER';

    if (rawRole === 'ADMIN') {
        return [
            { label: 'Home', path: '/' },
            { label: 'System Core', subMenu: systemCoreSubMenu, headerTitle: 'System & Analytics Core' },
            { label: 'Platform Features', subMenu: userAiSubMenu, headerTitle: 'AI Platform Suite' },
            { label: 'User Management', subMenu: userManagementSubMenu, headerTitle: 'User Administration' },
            { label: 'Testimonials', path: '/dashboard/admin/testimonials' },
            { label: 'Contact', path: '/contact' }
        ];
    }

    if (rawRole === 'NUTRITIONIST') {
        return [
            { label: 'Home', path: '/' },
            { label: 'Platform Features', subMenu: nutritionistPlatformSubMenu, headerTitle: 'Platform Features' },
            { label: 'Consultations', subMenu: nutritionistScheduleSubMenu, headerTitle: 'Consultations' },
            { label: 'Diet Builder', path: '/dashboard/nutritionist/builder', icon: 'restaurant_menu' },
            { label: 'Testimonials', path: '/testimonials' },
            { label: 'Contact', path: '/contact' }
        ];
    }

    // Standard Logged-in User
    return [
        { label: 'Home', path: '/' },
        { label: 'Platform Features', subMenu: userAiSubMenu, headerTitle: 'AI Platform Suite' },
        { label: 'Diet & Progress', subMenu: dietProgressSubMenu, headerTitle: 'Diet & Health Tracking' },
        { label: 'Consultation', subMenu: consultationSubMenu, headerTitle: 'Consultations & Billing' },
        { label: 'Testimonials', path: '/testimonials' },
        { label: 'Contact', path: '/contact' }
    ];
};

/**
 * Determines whether a navigation route item is currently active based on browser location.
 * 
 * @param {string} pathname - Current URL pathname
 * @param {string} itemPath - Target item URL path
 * @returns {boolean} True if route is currently active
 */
const checkIsActive = (pathname, itemPath) => {
    if (!itemPath) return false;
    if (pathname === itemPath) return true;
    if (itemPath === '/' || itemPath === '/dashboard/admin' || itemPath === '/dashboard/nutritionist') {
        return false;
    }
    return pathname.startsWith(itemPath + '/');
};

/**
 * Navbar Component
 * Main navigation header bar with brand logo, interactive dropdown menus, notification drawer,
 * quick links, and user authentication actions.
 */
const Navbar = () => {
    const location = useLocation();
    const navigate = useNavigate();
    const { user, logout, token } = useContext(AuthContext);
    const { isDark, toggleTheme } = useTheme();
    const [activeDropdown, setActiveDropdown] = useState(null);
    const [isNotificationOpen, setIsNotificationOpen] = useState(false);
    const navContainerRef = useRef(null);
    const dropdownRef = useRef(null);
    const notificationRef = useRef(null);

    const navItems = getNavItemsForRole(user);
    const rawRole = user?.role ? String(user.role).toUpperCase().replace('ROLE_', '') : 'GUEST';

    const [notifications, setNotifications] = useState([]);
    const [toastNotification, setToastNotification] = useState(null);
    const [chatUnread, setChatUnread] = useState(0);
    const [notificationsUnread, setNotificationsUnread] = useState(0);
    // Server notification ids already seen in this session; anything new and unread pops a toast
    const seenServerNotifIdsRef = useRef(null);

    useEffect(() => {
        seenServerNotifIdsRef.current = null;
        let cancelled = false;

        const loadNotifications = async () => {
            if (!user || !token) {
                setNotifications([]);
                setChatUnread(0);
                setNotificationsUnread(0);
                return;
            }
            const [listResult, countResult, chatResult] = await Promise.allSettled([
                api.get('/notifications/me', { params: { page: 0, size: 50 } }),
                api.get('/notifications/unread-count'),
                api.get('/conversations/unread'),
            ]);
            if (cancelled) return;

            if (listResult.status === 'fulfilled') {
                const rawNotifs = Array.isArray(listResult.value.data)
                    ? listResult.value.data
                    : (Array.isArray(listResult.value.data?.content) ? listResult.value.data.content : []);
                const items = rawNotifs.map((n) => ({
                    id: n.id,
                    title: n.title,
                    message: n.message,
                    time: n.timeAgo || 'Just now',
                    icon: n.icon || 'notifications',
                    path: n.targetUrl || n.path || (n.conversationId ? `/consultation-chat?conversationId=${encodeURIComponent(n.conversationId)}` : '/progress'),
                    targetUrl: n.targetUrl || n.path || (n.conversationId ? `/consultation-chat?conversationId=${encodeURIComponent(n.conversationId)}` : '/progress'),
                    type: n.type,
                    senderId: n.senderId,
                    conversationId: n.conversationId,
                    appointmentId: n.appointmentId,
                    transactionId: n.transactionId,
                    read: Boolean(n.readStatus),
                }));
                setNotifications(items);

                const serverItems = items.filter((n) => typeof n.id === 'number');
                if (seenServerNotifIdsRef.current === null) {
                    seenServerNotifIdsRef.current = new Set(serverItems.map((n) => String(n.id)));
                } else {
                    const fresh = serverItems.find((n) => !n.read && !seenServerNotifIdsRef.current.has(String(n.id)));
                    serverItems.forEach((n) => seenServerNotifIdsRef.current.add(String(n.id)));
                    if (fresh) {
                        setToastNotification(fresh);
                        setTimeout(() => setToastNotification(null), 8000);
                    }
                }
            }
            if (countResult.status === 'fulfilled') {
                setNotificationsUnread(Number(countResult.value.data?.total) || 0);
            }
            if (chatResult.status === 'fulfilled') {
                setChatUnread(Number(chatResult.value.data?.total) || 0);
            }
        };

        loadNotifications();

        // Live updates arrive on the existing authenticated stream. The interval is only a
        // fallback for proxies that buffer SSE and for the backend waking up from idle.
        const interval = setInterval(loadNotifications, 60000);
        const onLiveEvent = (event) => {
            loadNotifications();
            const detail = event?.detail;
            if (detail && (detail.title || detail.message || detail.preview || detail.description)) {
                const eventTitle = detail.title || (detail.preview ? 'New Consultation Message' : (detail.eventType === 'ADMIN_CREDIT' ? 'Wallet Credited' : 'Live Notification'));
                const eventMsg = detail.message || detail.preview || detail.description || '';
                const eventTarget = detail.targetUrl || detail.path || (detail.conversationId ? `/consultation-chat?conversationId=${encodeURIComponent(detail.conversationId)}` : (detail.transactionId ? '/transactions' : '/progress'));
                const liveToast = {
                    id: detail.id || `live_${Date.now()}`,
                    title: eventTitle,
                    message: eventMsg,
                    icon: detail.icon || (detail.conversationId ? 'forum' : (detail.eventType?.includes('CREDIT') ? 'account_balance_wallet' : 'notifications')),
                    path: eventTarget,
                    targetUrl: eventTarget,
                    type: detail.type || 'SYSTEM',
                    conversationId: detail.conversationId,
                    appointmentId: detail.appointmentId,
                    transactionId: detail.transactionId,
                    read: false
                };
                setToastNotification(liveToast);
                setTimeout(() => setToastNotification(null), 8000);
            }
        };

        window.addEventListener('nutrimunch_notification', onLiveEvent);
        window.addEventListener('nutrimunch_chat_message', onLiveEvent);
        window.addEventListener('nutrimunch_conversation_status', onLiveEvent);
        window.addEventListener('wallet_update', onLiveEvent);
        window.addEventListener('wallet_updated', onLiveEvent);
        window.addEventListener('appointment_updated', onLiveEvent);
        window.addEventListener('focus', loadNotifications);

        let bc;
        try {
            bc = new BroadcastChannel('nutrimunch_clinical_channel');
            bc.onmessage = () => loadNotifications();
        } catch (e) {}

        return () => {
            cancelled = true;
            clearInterval(interval);
            window.removeEventListener('nutrimunch_notification', onLiveEvent);
            window.removeEventListener('nutrimunch_chat_message', onLiveEvent);
            window.removeEventListener('nutrimunch_conversation_status', onLiveEvent);
            window.removeEventListener('wallet_update', onLiveEvent);
            window.removeEventListener('wallet_updated', onLiveEvent);
            window.removeEventListener('appointment_updated', onLiveEvent);
            window.removeEventListener('focus', loadNotifications);
            if (bc) bc.close();
        };
    }, [user, token]);

    useEffect(() => {
        setActiveDropdown(null);
        setIsNotificationOpen(false);
    }, [location.pathname]);

    // Handle Outside Click to Close Dropdowns safely
    useEffect(() => {
        const handleClickOutside = (event) => {
            if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
                setActiveDropdown(null);
            }
            if (notificationRef.current && !notificationRef.current.contains(event.target)) {
                setIsNotificationOpen(false);
            }
        };
        document.addEventListener('mousedown', handleClickOutside);
        return () => document.removeEventListener('mousedown', handleClickOutside);
    }, []);

    const handleLogout = () => {
        logout();
        navigate('/');
    };

    const handleNotificationClick = async (item) => {
        if (!item) return;
        const stringId = String(item.id);
        setNotifications(prev => prev.map(n => String(n.id) === stringId ? { ...n, read: true } : n));
        if (token && (typeof item.id === 'number' || !isNaN(Number(item.id)))) {
            api.put(`/notifications/${item.id}/read`).catch(() => {});
            setNotificationsUnread(prev => Math.max(0, prev - 1));
        }
        setIsNotificationOpen(false);
        setToastNotification(null);

        // Explicit routing metadata: targetUrl or path
        const destination = item.targetUrl || item.path;

        // 1. Consultation chat deep-linking
        if (item.conversationId || item.type === 'CONSULTATION_MSG' || destination?.includes('consultation-chat')) {
            if (location.pathname !== '/consultation-chat') {
                sessionStorage.setItem('nutrimunch_chat_return_path', location.pathname);
            }
            const convId = item.conversationId || (destination?.includes('conversationId=') ? destination.split('conversationId=')[1].split('&')[0] : null);
            if (convId) {
                navigate(`/consultation-chat?conversationId=${encodeURIComponent(convId)}`);
                return;
            }
            navigate('/consultation-chat');
            return;
        }

        // 2. Diet plans
        if (item.type === 'DIET_PLAN' || item.type === 'EXCLUSIVE_PLAN' || destination?.includes('diet-plan')) {
            navigate('/diet-plans');
            return;
        }

        // 3. Appointments & Schedule
        if (item.type === 'APPOINTMENT' || destination?.includes('appointment') || destination?.includes('schedule')) {
            if (destination && destination !== '/appointments' && destination !== '/dashboard/nutritionist/schedule') {
                navigate(destination);
                return;
            }
            const isNutritionist = rawRole.includes('NUTRITIONIST');
            navigate(isNutritionist ? '/dashboard/nutritionist/schedule' : '/appointments');
            return;
        }

        // 4. Wallet & Transactions
        if (item.type === 'WALLET' || item.transactionId || destination?.includes('transaction') || destination?.includes('wallet')) {
            navigate(destination || '/transactions');
            return;
        }

        // 5. Direct path fallback
        if (destination) {
            navigate(destination);
            return;
        }

        navigate('/progress');
    };

    const markAllAsRead = async () => {
        setNotifications(prev => prev.map(n => ({ ...n, read: true })));
        setNotificationsUnread(0);
        if (token) {
            api.put('/notifications/read-all').catch(() => {});
        }
    };

    const handleDeleteNotification = async (id, e) => {
        if (e) e.stopPropagation();
        const stringId = String(id);
        const removed = notifications.find(n => String(n.id) === stringId);
        setNotifications(prev => prev.filter(n => String(n.id) !== stringId));
        if (removed && !removed.read) {
            setNotificationsUnread(prev => Math.max(0, prev - 1));
        }
        if (token && (typeof id === 'number' || !isNaN(Number(id)))) {
            api.delete(`/notifications/${id}`).catch(() => {});
        }
    };

    const handleClearAllNotifications = async () => {
        setNotifications([]);
        setNotificationsUnread(0);
        if (token) {
            api.delete('/notifications/clear-all').catch(() => {});
        }
    };

    const handleDismissToast = (e) => {
        if (e) {
            e.preventDefault();
            e.stopPropagation();
        }
        setToastNotification(null);
    };

    const unreadCount = notificationsUnread;
    const displayName = user?.name || user?.username || (user?.firstName ? `${user.firstName} ${user.lastName || ''}`.trim() : 'User');
    const roleLabel = rawRole === 'ADMIN' ? 'Admin' : (rawRole === 'NUTRITIONIST') ? 'Nutritionist' : 'User';

    const getInitials = (name) => {
        if (!name) return 'U';
        const parts = name.trim().split(/\s+/).filter(Boolean);
        if (parts.length >= 2) {
            return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
        }
        return name.slice(0, 2).toUpperCase();
    };
    const userInitials = getInitials(displayName);

    const profilePath = rawRole === 'ADMIN' ? '/dashboard/admin/profile'
        : (rawRole === 'NUTRITIONIST') ? '/dashboard/nutritionist/profile'
        : '/profile';

    return (
        <>
            <div className="fixed top-4 left-4 right-4 z-50 pointer-events-none">
            <nav ref={navContainerRef} className={`mx-auto max-w-7xl backdrop-blur-2xl rounded-3xl md:rounded-3xl overflow-visible shadow-2xl pointer-events-auto transition-colors duration-300 ${
                isDark
                    ? 'bg-[#080b12]/85 border border-white/10 text-white shadow-black/50'
                    : 'bg-white/85 border border-slate-200/90 text-slate-800 shadow-slate-300/40'
            }`}>
                <div className="flex justify-between items-center px-3 sm:px-6 py-2.5 sm:py-3 gap-2">
                    <Link to="/" className={`font-headline-lg text-lg sm:text-xl font-bold flex items-center gap-2 whitespace-nowrap shrink-0 ${isDark ? 'text-white' : 'text-slate-900'}`}>
                        <span className="w-2.5 h-2.5 bg-[#a5d391] rounded-full shadow-[0_0_10px_rgba(165,211,145,0.8)]"></span>
                        NutriMunch <span className={`${isDark ? 'text-[#a5d391]' : 'text-emerald-600'} italic font-semibold`}>AI</span>
                    </Link>

                    {/* Desktop Navigation Items Container */}
                    <div
                        ref={dropdownRef}
                        className={`hidden lg:flex items-center gap-0.5 xl:gap-1 rounded-full px-2.5 xl:px-3.5 py-1 border mx-1 xl:mx-2 shrink-0 shadow-inner ${
                            isDark ? 'bg-white/5 border-white/10' : 'bg-slate-100/90 border-slate-200'
                        }`}
                    >
                        {(() => {
                            const isStandaloneActive = navItems.some(nav => !nav.subMenu && checkIsActive(location.pathname, nav.path));
                            return navItems.map(item => {
                                if (item.subMenu) {
                                    const isOpen = activeDropdown === item.label;
                                    const isChildActive = !isStandaloneActive && item.subMenu.some(sub => checkIsActive(location.pathname, sub.path));

                                    return (
                                        <div
                                            key={item.label}
                                            className="relative"
                                            onMouseEnter={() => setActiveDropdown(item.label)}
                                            onMouseLeave={() => setActiveDropdown(null)}
                                        >
                                            <button
                                                type="button"
                                                onClick={() => setActiveDropdown(prev => prev === item.label ? null : item.label)}
                                                className={`px-3 py-1.5 rounded-full text-xs font-semibold transition-all whitespace-nowrap inline-flex items-center justify-center gap-1 leading-none cursor-pointer ${
                                                    isChildActive || isOpen 
                                                        ? (isDark ? 'bg-[#a5d391]/20 text-[#a5d391] border border-[#a5d391]/30 shadow-sm' : 'bg-emerald-500/15 text-emerald-700 border border-emerald-500/30 shadow-sm')
                                                        : (isDark ? 'text-white/70 hover:text-white hover:bg-white/5' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/60')
                                                }`}
                                            >
                                                <span>{item.label}</span>
                                                <span className={`material-symbols-outlined text-sm transition-transform duration-200 ${isOpen ? 'rotate-180' : ''}`}>expand_more</span>
                                            </button>

                                            {/* Dropdown for SubMenus */}
                                            {isOpen && (
                                                <div className="absolute top-full left-0 pt-2 w-72 z-50">
                                                    <div className={`backdrop-blur-2xl rounded-2xl p-2 shadow-2xl animate-in fade-in slide-in-from-top-1 duration-150 ${
                                                        isDark ? 'bg-[#080b12]/95 border border-white/10' : 'bg-white/95 border border-slate-200 shadow-xl'
                                                    }`}>
                                                        <div className={`text-[10px] font-black uppercase tracking-widest px-3 py-1.5 ${isDark ? 'text-[#a5d391]' : 'text-emerald-600'}`}>
                                                            {item.headerTitle || item.label}
                                                        </div>
                                                        {item.subMenu.map(sub => {
                                                            const isSubActive = checkIsActive(location.pathname, sub.path);
                                                            return (
                                                                <Link
                                                                    key={sub.label}
                                                                    to={sub.path}
                                                                    onClick={() => setActiveDropdown(null)}
                                                                    className={`flex items-start gap-3 p-2.5 rounded-xl transition-all ${
                                                                        isSubActive 
                                                                            ? (isDark ? 'bg-[#a5d391]/20 text-[#a5d391] border border-[#a5d391]/30' : 'bg-emerald-50 text-emerald-800 border border-emerald-200')
                                                                            : (isDark ? 'text-white/80 hover:bg-white/5 hover:text-white' : 'text-slate-700 hover:bg-slate-100 hover:text-slate-900')
                                                                    }`}
                                                                >
                                                                    <span className={`material-symbols-outlined text-lg mt-0.5 ${isDark ? 'text-[#a5d391]' : 'text-emerald-600'}`}>{sub.icon}</span>
                                                                    <div>
                                                                        <div className={`text-xs font-bold ${isDark ? 'text-white' : 'text-slate-800'}`}>{sub.label}</div>
                                                                        <div className={`text-[10px] ${isDark ? 'text-white/50' : 'text-slate-500'} mt-0.5`}>{sub.desc}</div>
                                                                    </div>
                                                                </Link>
                                                            );
                                                        })}
                                                    </div>
                                                </div>
                                            )}
                                        </div>
                                    );
                                }

                                const isActive = checkIsActive(location.pathname, item.path);
                                return (
                                    <Link
                                        key={item.label}
                                        to={item.path}
                                        className={`px-3 py-1.5 rounded-full text-xs font-semibold transition-all whitespace-nowrap inline-flex items-center justify-center leading-none ${
                                            isActive 
                                                ? (isDark ? 'bg-[#a5d391]/20 text-[#a5d391] border border-[#a5d391]/30 shadow-sm' : 'bg-emerald-500/15 text-emerald-700 border border-emerald-500/30 shadow-sm')
                                                : (isDark ? 'text-white/70 hover:text-white hover:bg-white/5' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/60')
                                        }`}
                                    >
                                        {item.label}
                                    </Link>
                                );
                            });
                        })()}
                    </div>

                    {/* Right User Actions & Controls (Theme Toggle, Notifications, Mobile Toggle, Login/Profile) */}
                    <div className="flex items-center gap-1.5 sm:gap-2.5 xl:gap-3 shrink-0">
                        {/* Consultation Chat Button (clients and nutritionists only) */}
                        {user && rawRole !== 'ADMIN' && (
                            <button
                                type="button"
                                onClick={() => {
                                    if (location.pathname !== '/consultation-chat') {
                                        sessionStorage.setItem('nutrimunch_chat_return_path', location.pathname);
                                    }
                                    navigate('/consultation-chat');
                                }}
                                aria-label={chatUnread > 0
                                    ? `Clinical Consultation Chat, ${chatUnread} unread message${chatUnread === 1 ? '' : 's'}`
                                    : 'Clinical Consultation Chat'}
                                className={`relative w-8 h-8 sm:w-9 sm:h-9 rounded-full flex items-center justify-center transition-all cursor-pointer shadow-sm ${
                                    isDark
                                        ? 'bg-white/5 hover:bg-white/10 border border-white/10 hover:border-[#a5d391]/40 text-white/80 hover:text-[#a5d391]'
                                        : 'bg-slate-100 hover:bg-slate-200 border border-slate-200 hover:border-emerald-500/40 text-slate-700 hover:text-emerald-700'
                                }`}
                                title="Consultation Chat with Nutritionist"
                            >
                                <span className="material-symbols-outlined text-base sm:text-lg">forum</span>
                                {chatUnread > 0 && (
                                    <span className="absolute -top-1 -right-1 min-w-[16px] h-4 px-1 rounded-full bg-rose-500 text-white font-black text-[9px] leading-4 text-center shadow-[0_0_8px_rgba(244,63,94,0.8)]">
                                        {chatUnread > 99 ? '99+' : chatUnread}
                                    </span>
                                )}
                            </button>
                        )}

                        {/* Notification Bell Button & Dropdown */}
                        <div ref={notificationRef} className="relative">
                            <button
                                type="button"
                                onClick={() => setIsNotificationOpen(prev => !prev)}
                                aria-label="Notifications"
                                className={`relative w-8 h-8 sm:w-9 sm:h-9 rounded-full flex items-center justify-center transition-all cursor-pointer shadow-sm ${
                                    isDark
                                        ? 'bg-white/5 hover:bg-white/10 border border-white/10 text-white/80 hover:text-white'
                                        : 'bg-slate-100 hover:bg-slate-200 border border-slate-200 text-slate-700 hover:text-slate-900'
                                }`}
                            >
                                <span className="material-symbols-outlined text-base sm:text-lg">notifications</span>
                                {unreadCount > 0 && (
                                    <span className="absolute -top-1 -right-1 w-4 h-4 rounded-full bg-emerald-400 text-[#080b12] font-black text-[9px] flex items-center justify-center shadow-[0_0_8px_rgba(52,211,153,0.8)] animate-pulse">
                                        {unreadCount}
                                    </span>
                                )}
                            </button>

                            {/* Notification Popover Dropdown */}
                            {isNotificationOpen && (
                                <div className="absolute right-0 top-full pt-3 w-80 sm:w-96 max-w-[calc(100vw-2rem)] z-[99999]">
                                    <div className={`backdrop-blur-2xl rounded-3xl p-4 shadow-2xl space-y-3 animate-in fade-in slide-in-from-top-2 duration-150 ${
                                        isDark
                                            ? 'bg-[#080b12]/95 border border-white/15 text-white'
                                            : 'bg-white/95 border border-slate-200 text-slate-800 shadow-slate-300/50'
                                    }`}>
                                        <div className={`flex items-center justify-between pb-2 border-b ${isDark ? 'border-white/10' : 'border-slate-200'}`}>
                                            <div className="flex items-center gap-2">
                                                <span className={`material-symbols-outlined text-base ${isDark ? 'text-[#a5d391]' : 'text-emerald-600'}`}>notifications_active</span>
                                                <h4 className={`text-sm font-bold font-hero-display ${isDark ? 'text-white' : 'text-slate-900'}`}>Notifications</h4>
                                                {unreadCount > 0 && (
                                                    <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full border ${
                                                        isDark ? 'bg-[#a5d391]/20 text-[#a5d391] border-[#a5d391]/30' : 'bg-emerald-100 text-emerald-800 border-emerald-300'
                                                    }`}>
                                                        {unreadCount} new
                                                    </span>
                                                )}
                                            </div>
                                            <div className="flex items-center gap-2">
                                                {unreadCount > 0 && (
                                                    <button
                                                        onClick={markAllAsRead}
                                                        className={`text-[11px] font-semibold transition-colors cursor-pointer ${isDark ? 'text-white/50 hover:text-[#a5d391]' : 'text-slate-500 hover:text-emerald-700'}`}
                                                    >
                                                        Mark read
                                                    </button>
                                                )}
                                                {notifications.length > 0 && (
                                                    <button
                                                        onClick={handleClearAllNotifications}
                                                        className="text-[11px] text-red-400/80 hover:text-red-500 font-semibold transition-colors cursor-pointer flex items-center gap-0.5"
                                                    >
                                                        <span className="material-symbols-outlined text-xs">delete_sweep</span>
                                                        Clear
                                                    </button>
                                                )}
                                            </div>
                                        </div>

                                        {/* Notifications List */}
                                        <div className="space-y-2 max-h-72 overflow-y-auto pr-1">
                                            {!user ? (
                                                <div className="p-4 text-center space-y-2">
                                                    <div className={`w-10 h-10 rounded-full flex items-center justify-center mx-auto border ${
                                                        isDark ? 'bg-white/5 text-white/40 border-white/10' : 'bg-slate-100 text-slate-400 border-slate-200'
                                                    }`}>
                                                        <span className="material-symbols-outlined">notifications_off</span>
                                                    </div>
                                                    <div className={`text-xs font-bold ${isDark ? 'text-white' : 'text-slate-800'}`}>No New Notifications</div>
                                                    <p className={`text-[11px] leading-relaxed ${isDark ? 'text-white/50' : 'text-slate-500'}`}>
                                                        Sign in to receive personalized AI macro target updates and live nutritionist booking alerts.
                                                    </p>
                                                    <Link
                                                        to="/login"
                                                        onClick={() => setIsNotificationOpen(false)}
                                                        className="inline-block mt-2 px-4 py-1.5 rounded-full bg-[#a5d391] text-black font-bold text-xs hover:bg-white transition-all shadow-md"
                                                    >
                                                        Sign In Now
                                                    </Link>
                                                </div>
                                            ) : notifications.length === 0 ? (
                                                <div className={`p-4 text-center text-xs ${isDark ? 'text-white/40' : 'text-slate-500'}`}>
                                                    No new notifications at this time.
                                                </div>
                                            ) : (
                                                notifications.map((n) => (
                                                    <div
                                                        key={n.id}
                                                        onClick={() => handleNotificationClick(n)}
                                                        className={`p-3 rounded-2xl border transition-all cursor-pointer flex items-start gap-3 group ${
                                                            !n.read 
                                                                ? (isDark ? 'bg-[#a5d391]/10 border-[#a5d391]/30 hover:border-[#a5d391]/60' : 'bg-emerald-50 border-emerald-200 hover:border-emerald-400')
                                                                : (isDark ? 'bg-white/5 border-white/10 hover:border-white/20' : 'bg-slate-50 border-slate-200 hover:border-slate-300')
                                                        }`}
                                                    >
                                                        <div className={`w-8 h-8 rounded-xl flex items-center justify-center shrink-0 mt-0.5 ${!n.read ? 'bg-[#a5d391] text-black' : (isDark ? 'bg-white/10 text-white/60' : 'bg-slate-200 text-slate-600')}`}>
                                                            <span className="material-symbols-outlined text-base">{n.icon || 'notifications'}</span>
                                                        </div>
                                                        <div className="flex-grow min-w-0">
                                                            <div className="flex justify-between items-start gap-1">
                                                                <div className={`text-xs font-bold truncate ${isDark ? 'text-white group-hover:text-[#a5d391]' : 'text-slate-800 group-hover:text-emerald-700'}`}>
                                                                    {n.title}
                                                                </div>
                                                                <span className={`text-[9px] shrink-0 ${isDark ? 'text-white/40' : 'text-slate-400'}`}>{n.time}</span>
                                                            </div>
                                                            <p className={`text-[11px] leading-relaxed mt-0.5 line-clamp-2 ${isDark ? 'text-white/60' : 'text-slate-600'}`}>
                                                                {n.message}
                                                            </p>
                                                        </div>
                                                        <div className="flex items-center gap-1 shrink-0 mt-0.5">
                                                            {!n.read && (
                                                                <span className="w-2 h-2 rounded-full bg-emerald-400 shrink-0 shadow-[0_0_6px_rgba(52,211,153,0.9)]"></span>
                                                            )}
                                                            <button
                                                                onClick={(e) => handleDeleteNotification(n.id, e)}
                                                                className={`p-1 rounded-lg transition-colors cursor-pointer ${isDark ? 'text-white/30 hover:text-red-400 hover:bg-white/10' : 'text-slate-400 hover:text-red-500 hover:bg-slate-200'}`}
                                                                title="Delete notification"
                                                            >
                                                                <span className="material-symbols-outlined text-sm">delete</span>
                                                            </button>
                                                        </div>
                                                    </div>
                                                ))
                                            )}
                                        </div>
                                    </div>
                                </div>
                            )}
                        </div>

                        {/* Theme Toggle Button (Light / Dark Switcher) */}
                        <button
                            type="button"
                            onClick={toggleTheme}
                            aria-label={isDark ? "Switch to light theme" : "Switch to dark theme"}
                            title={isDark ? "Switch to Light Theme (Light Blue & Green/Purple)" : "Switch to Dark Theme"}
                            className={`relative w-8 h-8 sm:w-9 sm:h-9 rounded-full flex items-center justify-center transition-all duration-300 cursor-pointer shadow-sm group ${
                                isDark
                                    ? 'bg-white/5 hover:bg-white/10 border border-white/10 text-amber-300 hover:text-amber-200 hover:border-amber-400/40 hover:shadow-[0_0_12px_rgba(252,211,77,0.3)]'
                                    : 'bg-slate-100 hover:bg-slate-200 border border-slate-200 text-indigo-600 hover:text-indigo-800 hover:border-indigo-400/40 hover:shadow-[0_0_12px_rgba(99,102,241,0.25)]'
                            }`}
                        >
                            <span className={`material-symbols-outlined text-base sm:text-lg transition-transform duration-500 group-hover:scale-110 ${isDark ? 'rotate-0' : 'rotate-180'}`}>
                                {isDark ? 'light_mode' : 'dark_mode'}
                            </span>
                        </button>

                        {/* Extreme Right: User Profile Pill (Desktop only; moved to mobile bottom dock on mobile) & Logout OR Login / Sign up Button */}
                        {user ? (
                            <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
                                <Link
                                    to={profilePath}
                                    title={`${displayName} • Role: ${roleLabel} • View Profile`}
                                    className={`hidden lg:flex group relative items-center gap-1.5 sm:gap-2 px-2 sm:px-2.5 py-1.5 rounded-full transition-all text-xs font-bold cursor-pointer shadow-sm shrink-0 ${
                                        isDark
                                            ? 'bg-white/5 hover:bg-white/10 border border-white/10 hover:border-[#a5d391]/40 text-white'
                                            : 'bg-slate-100 hover:bg-slate-200 border border-slate-200 hover:border-emerald-500/40 text-slate-800'
                                    }`}
                                >
                                    {/* User Initials Avatar Circle */}
                                    <div className="w-6 h-6 rounded-full bg-[#a5d391] text-black font-black text-[10px] flex items-center justify-center border border-white/20 group-hover:border-[#a5d391] shrink-0 overflow-hidden shadow-sm">
                                        {user?.avatar && !user.avatar.includes('ui-avatars.com') ? (
                                            <img
                                                src={user.avatar}
                                                alt={displayName}
                                                className="w-full h-full object-cover"
                                                onError={(e) => { e.currentTarget.style.display = 'none'; }}
                                            />
                                        ) : (
                                            <span>{userInitials}</span>
                                        )}
                                    </div>

                                    {/* Role Badge */}
                                    <span className={`hidden xl:inline-block px-2 py-0.5 rounded-full text-[9px] font-black uppercase tracking-wider shrink-0 ${
                                        rawRole === 'ADMIN' 
                                            ? (isDark ? 'bg-purple-500/20 text-purple-300 border border-purple-500/30' : 'bg-purple-100 text-purple-800 border border-purple-300')
                                            : (rawRole === 'NUTRITIONIST') 
                                                ? (isDark ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/30' : 'bg-sky-100 text-sky-800 border border-sky-300')
                                                : (isDark ? 'bg-[#a5d391]/20 text-[#a5d391] border border-[#a5d391]/30' : 'bg-emerald-100 text-emerald-800 border border-emerald-300')
                                    }`}>
                                        {roleLabel}
                                    </span>

                                    {/* Hover Tooltip Popup displaying User Name & Role */}
                                    <div className="absolute top-full left-1/2 -translate-x-1/2 mt-2.5 hidden group-hover:flex flex-col items-center z-50 pointer-events-none animate-in fade-in zoom-in-95 duration-150">
                                        <div className={`w-2 h-2 rotate-45 -mb-1 border-t border-l ${
                                            isDark ? 'bg-[#080b12] border-white/20' : 'bg-white border-slate-300'
                                        }`}></div>
                                        <div className={`backdrop-blur-xl border px-3 py-1.5 rounded-xl shadow-2xl text-[10px] font-bold whitespace-nowrap flex items-center gap-1.5 ${
                                            isDark ? 'bg-[#080b12]/95 border-white/20 text-white' : 'bg-white/95 border-slate-200 text-slate-800 shadow-slate-300/40'
                                        }`}>
                                            <span className="w-1.5 h-1.5 rounded-full bg-[#a5d391] animate-pulse"></span>
                                            <span className={`font-semibold ${isDark ? 'text-white' : 'text-slate-900'}`}>{displayName}</span>
                                            <span className={isDark ? 'text-white/40' : 'text-slate-400'}>•</span>
                                            <span className={`${isDark ? 'text-[#a5d391]' : 'text-emerald-600'} font-black uppercase`}>{roleLabel}</span>
                                        </div>
                                    </div>
                                </Link>

                                <button
                                    onClick={handleLogout}
                                    className="cursor-pointer bg-red-500/10 text-red-400 px-2.5 sm:px-3 py-1.5 rounded-full text-xs font-bold border border-red-500/20 hover:bg-red-500 hover:text-white transition-all shadow-sm shrink-0 whitespace-nowrap"
                                >
                                    Logout
                                </button>
                            </div>
                        ) : (
                            <Link
                                to="/login"
                                className="cursor-pointer bg-gradient-to-r from-[#a5d391] to-[#7ec362] text-black font-bold px-3 sm:px-5 py-1.5 sm:py-2 rounded-full text-xs shadow-[0_0_15px_rgba(165,211,145,0.4)] hover:shadow-[0_0_25px_rgba(165,211,145,0.8)] transition-all hover:-translate-y-0.5 whitespace-nowrap"
                            >
                                Login<span className="hidden min-[480px]:inline"> / Sign up</span>
                            </Link>
                        )}
                    </div>
                </div>
            </nav>
        </div>

            {/* Real-Time Push Notification Toast Banner */}
            {toastNotification && (
                <div className="fixed bottom-20 sm:bottom-6 right-3 sm:right-6 left-3 sm:left-auto z-[99999] max-w-md w-auto sm:w-full animate-bounce-in shadow-2xl pointer-events-auto">
                    <div
                        onClick={() => handleNotificationClick(toastNotification)}
                        className="bg-[#121f18] border border-[#a5d391]/40 rounded-2xl p-4 shadow-2xl shadow-emerald-950/90 backdrop-blur-xl flex items-start gap-4 pointer-events-auto cursor-pointer hover:border-[#a5d391] transition-all group"
                    >
                        <div className="w-10 h-10 rounded-xl bg-[#a5d391]/20 flex items-center justify-center shrink-0 border border-[#a5d391]/30 group-hover:scale-105 transition-transform">
                            <span className="material-symbols-outlined text-[#a5d391] animate-pulse text-xl">
                                {toastNotification.icon || 'notifications_active'}
                            </span>
                        </div>
                        <div className="flex-1 min-w-0">
                            <div className="flex items-center justify-between gap-2 mb-1">
                                <span className="text-[10px] font-black uppercase tracking-wider text-[#a5d391] bg-[#a5d391]/10 px-2 py-0.5 rounded-full border border-[#a5d391]/20">
                                    {toastNotification.type || 'Notification'}
                                </span>
                                <button
                                    type="button"
                                    onClick={handleDismissToast}
                                    className="text-white/40 hover:text-white transition-colors p-1 rounded-lg hover:bg-white/10 cursor-pointer flex items-center justify-center"
                                    title="Dismiss"
                                >
                                    <span className="material-symbols-outlined text-sm">close</span>
                                </button>
                            </div>
                            <h4 className="text-sm font-bold text-white group-hover:text-[#a5d391] transition-colors truncate">
                                {toastNotification.title || 'Live Update Received'}
                            </h4>
                            <p className="text-xs text-white/70 line-clamp-2 mt-0.5">{toastNotification.message}</p>
                            <div className="mt-3 flex items-center gap-3">
                                <button
                                    type="button"
                                    onClick={(e) => {
                                        e.stopPropagation();
                                        handleNotificationClick(toastNotification);
                                    }}
                                    className="text-xs font-semibold text-black bg-[#a5d391] hover:bg-[#8cc476] px-3.5 py-1.5 rounded-lg transition-all flex items-center gap-1 shadow-md shadow-[#a5d391]/20 cursor-pointer"
                                >
                                    <span>View Details</span>
                                    <span className="material-symbols-outlined text-xs">arrow_forward</span>
                                </button>
                                <button
                                    type="button"
                                    onClick={handleDismissToast}
                                    className="text-xs font-medium text-white/50 hover:text-white cursor-pointer px-2 py-1 rounded-lg hover:bg-white/5 transition-colors"
                                >
                                    Dismiss
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            )}

        </>
    );
};

export default Navbar;

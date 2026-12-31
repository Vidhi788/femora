import { useCallback, useEffect, useState } from "react";

import Toast from "./components/Toast.jsx";
import Dashboard from "./pages/Dashboard.jsx";
import Login from "./pages/Login.jsx";
import Register from "./pages/Register.jsx";
import Yoga from "./pages/Yoga.jsx";
import PcosChecker from "./pages/PcosChecker.jsx";
import PregnancyChecker from "./pages/PregnancyChecker.jsx";
import GeneralChecker from "./pages/GeneralChecker.jsx";
import BackPainChecker from "./pages/BackPainChecker.jsx";
import ProductsPage from "./pages/ProductsPage.jsx";
import DoctorFinder from "./pages/Doctorfinder.jsx";
import PeriodPainYoga from "./pages/yoga/PeriodPainYoga.jsx";
import PcosYoga from "./pages/yoga/PcosYoga.jsx";
import MenopauseYoga from "./pages/yoga/MenopauseYoga.jsx";
import FoodDiet from "./pages/yoga/FoodDiet.jsx";
import Settings from "./pages/Settings.jsx";
import HelpSupport from "./pages/HelpSupport.jsx";

import { applyTheme, getStoredTheme } from "./theme.js";
import { apiFetch } from "./api/http.js";

import "./styles/auth.css";

const STORAGE_KEY = "femoraUser";
const API_BASE =
  import.meta.env.VITE_API_URL || "http://localhost:8080";



// Read saved user session.
function readStoredUser() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);

    if (!raw) return null;

    const parsed = JSON.parse(raw);

    return parsed && typeof parsed === "object"
      ? parsed
      : null;
  } catch {
    return null;
  }
}

function savedScreen() {
  const route = window.history.state?.femora;
  return route && route.page !== "register" ? route : { page: "dashboard", nav: "Overview" };
}

function App() {
  const [user, setUser] = useState(readStoredUser);

  const [{ page, nav }, renderPage] = useState(() => ({
    page: user?.userId ? "checking" : "login",
    nav: "Overview",
  }));

  // Keep one inner screen above Overview, even for checker → doctor or yoga details.
  // Only screen names belong in history, never form data or session credentials.
  const setPage = useCallback((next, section = "Overview") => {
    const route = { page: next, nav: section };
    const current = window.history.state?.femora;
    if (next === "login" && current?.page === "register") {
      window.history.back();
      return;
    } else if (next === "login") {
      window.history.replaceState(null, "");
    } else if (next === "dashboard" && section === "Overview") {
      if (current && current.page !== "register") {
        window.history.back();
        return;
      }
      window.history.replaceState(null, "");
    } else if (current) {
      window.history.replaceState({ femora: route }, "");
    } else {
      window.history.pushState({ femora: route }, "");
    }
    renderPage(route);
  }, []);

  const openSection = useCallback((section) => setPage("dashboard", section), [setPage]);

  useEffect(() => {
    function restore() {
      const route = window.history.state?.femora;
      if (!user?.userId) {
        renderPage({ page: route?.page === "register" ? "register" : "login", nav: "Overview" });
      } else if (page !== "checking") {
        renderPage(savedScreen());
      }
    }
    window.addEventListener("popstate", restore);
    return () => window.removeEventListener("popstate", restore);
  }, [user, page]);

  const [toast, setToast] = useState(null);

  // Toast notification.
  const showToast = useCallback((next) => {
    setToast({
      ...next,
      id: Date.now(),
    });
  }, []);

  const dismissToast = useCallback(() => {
    setToast(null);
  }, []);

  // Check saved user profile when the app opens.
  useEffect(() => {
    if (page !== "checking" || !user?.userId) {
      return undefined;
    }

    let cancelled = false;

    apiFetch(
      `${API_BASE}/api/profile?userId=${encodeURIComponent(
        user.userId
      )}`
    )
      .then(() => {
        if (cancelled) return;
        renderPage(savedScreen());
      })
      .catch(() => {
        if (!cancelled) setPage("dashboard");
      });

    return () => {
      cancelled = true;
    };
  }, [page, user, setPage]);

  // Apply application theme.
  useEffect(() => {
    applyTheme(getStoredTheme());
  }, [page, user]);

  // Start selected pages at the top.
  useEffect(() => {
    if (
      page.startsWith("yoga") ||
      [
        "pcos",
        "pregnancy",
        "general",
        "backpain",
        "products",
        "doctors",
        "settings",
        "help",
      ].includes(page)
    ) {
      window.scrollTo({ top: 0 });
    }
  }, [page]);

  // Handle expired or invalid JWT.
  useEffect(() => {
    function onExpired() {
      try {
        window.localStorage.removeItem(STORAGE_KEY);
      } catch {
        // Ignore storage errors.
      }

      setUser(null);
      setPage("login");

      showToast({
        tone: "info",
        title: "Please sign in again",
        message: "Your session has ended.",
      });
    }

    window.addEventListener(
      "femora:unauthorized",
      onExpired
    );

    return () => {
      window.removeEventListener(
        "femora:unauthorized",
        onExpired
      );
    };
  }, [showToast, setPage]);

  // Save authenticated user and open dashboard.
  function handleAuthenticated(nextUser, message) {
    try {
      window.localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify(nextUser)
      );
    } catch {
      // Ignore storage errors.
    }

    setUser(nextUser);
    setPage("dashboard");

    showToast({
      tone: "good",
      title: `Welcome, ${nextUser.name || "friend"}`,
      message: message || "Your Femora dashboard is ready.",
    });
  }

  // Logout.
  function handleLogout() {
    try {
      window.localStorage.removeItem(STORAGE_KEY);
    } catch {
      // Ignore storage errors.
    }

    setUser(null);
    setPage("login");

    showToast({
      tone: "info",
      title: "Signed out",
      message: "Take care of yourself - see you soon.",
    });
  }

  // If a page detects a missing profile, return to dashboard.
  const handleProfileMissing = useCallback(() => {
    setPage("dashboard");
  }, [setPage]);

  // Navigation functions.
  const openYoga = useCallback(() => setPage("yoga"), [setPage]);
  const openPcos = useCallback(() => setPage("pcos"), [setPage]);
  const openPregnancy = useCallback(
    () => setPage("pregnancy"),
    [setPage]
  );
  const openGeneral = useCallback(
    () => setPage("general"),
    [setPage]
  );
  const openBackPain = useCallback(
    () => setPage("backpain"),
    [setPage]
  );
  const openProducts = useCallback(
    () => setPage("products"),
    [setPage]
  );
  const openDoctors = useCallback(
    () => setPage("doctors"),
    [setPage]
  );
  const openSettings = useCallback(
    () => setPage("settings"),
    [setPage]
  );
  const openHelp = useCallback(() => setPage("help"), [setPage]);

  return (
    <>
      {page === "register" ? (
        <Register
          key="register"
          onNavigate={setPage}
          onAuthenticated={handleAuthenticated}
          onToast={showToast}
        />
      ) : page === "checking" && user ? (
        <main
          key="checking"
          style={{
            minHeight: "100vh",
            display: "grid",
            placeItems: "center",
            color: "var(--ink-500, #7a6a6f)",
          }}
        >
          <p>Loading your space...</p>
        </main>
      ) : page === "pcos" && user ? (
        <PcosChecker
          key="pcos"
          user={user}
          onToast={showToast}
          onProfileMissing={handleProfileMissing}
          onBack={() => setPage("dashboard")}
          onFindDoctor={openDoctors}
        />
      ) : page === "pregnancy" && user ? (
        <PregnancyChecker
          key="pregnancy"
          user={user}
          onToast={showToast}
          onBack={() => setPage("dashboard")}
          onFindDoctor={openDoctors}
        />
      ) : page === "general" && user ? (
        <GeneralChecker
          key="general"
          user={user}
          onToast={showToast}
          onBack={() => setPage("dashboard")}
          onFindDoctor={openDoctors}
        />
      ) : page === "backpain" && user ? (
        <BackPainChecker
          key="backpain"
          user={user}
          onToast={showToast}
          onBack={() => setPage("dashboard")}
          onFindDoctor={openDoctors}
        />
      ) : page === "products" && user ? (
        <ProductsPage
          key="products"
          onBack={() => setPage("dashboard")}
        />
      ) : page === "doctors" && user ? (
        <DoctorFinder
          key="doctors"
          onBack={() => setPage("dashboard")}
        />
      ) : page === "settings" && user ? (
        <Settings
          key="settings"
          user={user}
          onToast={showToast}
          onProfileMissing={handleProfileMissing}
          onBack={() => setPage("dashboard")}
        />
      ) : page === "help" && user ? (
        <HelpSupport
          key="help"
          user={user}
          onToast={showToast}
          onBack={() => setPage("dashboard")}
        />
      ) : page === "yoga" && user ? (
        <Yoga key="yoga" onNavigate={setPage} />
      ) : page === "yoga-period-pain" && user ? (
        <PeriodPainYoga
          key="yoga-period-pain"
          onNavigate={setPage}
        />
      ) : page === "yoga-pcos" && user ? (
        <PcosYoga
          key="yoga-pcos"
          onNavigate={setPage}
        />
      ) : page === "yoga-menopause" && user ? (
        <MenopauseYoga
          key="yoga-menopause"
          onNavigate={setPage}
        />
      ) : page === "yoga-diet" && user ? (
        <FoodDiet
          key="yoga-diet"
          onNavigate={setPage}
        />
      ) : page === "dashboard" && user ? (
        <Dashboard
          key="dashboard"
          activeNav={nav}
          setActiveNav={openSection}
          user={user}
          onLogout={handleLogout}
          onToast={showToast}
          onProfileMissing={handleProfileMissing}
          onOpenYoga={openYoga}
          onOpenPcos={openPcos}
          onOpenPregnancy={openPregnancy}
          onOpenGeneral={openGeneral}
          onOpenBackPain={openBackPain}
          onOpenProducts={openProducts}
          onOpenDoctors={openDoctors}
          onOpenSettings={openSettings}
          onOpenHelp={openHelp}
        />
      ) : (
        <Login
          key="login"
          onNavigate={setPage}
          onAuthenticated={handleAuthenticated}
          onToast={showToast}
        />
      )}

      <Toast
        key={toast?.id ?? "empty"}
        toast={toast}
        onClose={dismissToast}
      />
    </>
  );
}

export default App;

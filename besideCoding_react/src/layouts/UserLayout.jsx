// src/layouts/UserLayout.jsx
import React, { useEffect } from "react";
import { Outlet, useLocation, useNavigate, useMatch } from "react-router-dom";
import Navbar from "../components/Navbar";
import ProblemNavbar from "../components/ProblemNavbar";
import AssistantPanel from "../components/AssistantPanel";
import Swal from "sweetalert2";
import useSessionUser from "../components/useSessionUser"; // Import the new hook

// Pages that render without a signed-in user (and without the navbar).
const PUBLIC_ROUTES = ["/", "/signin", "/signup"];

const UserLayout = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const { pathname } = location;
  const problemMatch = useMatch("/problem/:id");
  const routeProblemId = problemMatch ? Number(problemMatch.params.id) : NaN;
  const assistantProblemId = Number.isFinite(routeProblemId) ? routeProblemId : null;

  const shouldHideNavbar = PUBLIC_ROUTES.includes(pathname);
  const isProblemDetailPage = /^\/problem\/[^/]+$/.test(pathname);

  

  // Re-checked on every navigation: this layout stays mounted from /signin to /profile.
  const { user, loading } = useSessionUser(pathname);

  useEffect(() => {
    if (!loading && !user && !PUBLIC_ROUTES.includes(pathname)) {
      Swal.fire({
        title: "Please Log In",
        text: "You must be logged in to access this page.",
        imageUrl: "https://media.giphy.com/media/v1.Y2lkPTc5MGI3NjExdzU2cml5ZmM2ZGNvNmR6bnloZTliNmNiaDZxYWJyaGF5MmN5aWZsMCZlcD12MV9naWZzX3NlYXJjaCZjdD1n/kR7ZcmWilyVi0/giphy.gif",
        imageWidth: 100,
        imageHeight: 100,
        background: "#1e1e1e",
        color: "#fff",
        confirmButtonText: "Login",
        confirmButtonColor: "#22c55e",
        allowOutsideClick: false,
        allowEscapeKey: false,
        customClass: {
          popup: 'rounded-2xl shadow-xl',
          title: 'text-white text-lg font-bold',
          confirmButton: 'bg-green-600 hover:bg-green-700 text-white font-semibold rounded-lg px-6 py-2',
        },
        showClass: {
          popup: 'animate__animated animate__fadeInDown',
        },
        hideClass: {
          popup: 'animate__animated animate__fadeOutUp',
        },
      }).then((result) => {
        if (result.isConfirmed) {
          navigate("/signin");
        }
      });
    }
  }, [loading, user, pathname, navigate]);

  // Only block the screen on the first check; signed-in users keep their page while it re-validates.
  if (loading && !user) {
    return (
      <div className="text-white p-4 bg-[#1e1e1e] min-h-screen flex items-center justify-center">
        Loading session...
      </div>
    );
  }

  return (
    <div>
      {!shouldHideNavbar && (isProblemDetailPage ? <ProblemNavbar /> : <Navbar />)}
      {user || shouldHideNavbar ? <Outlet context={{ user }} /> : null}
      {user && !shouldHideNavbar && <AssistantPanel problemId={assistantProblemId} />}
    </div>
  );
};


export default UserLayout;

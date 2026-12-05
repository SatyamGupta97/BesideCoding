// src/layouts/AdminLayout.jsx
import React, { useEffect, useState } from "react";
import { Navigate, Outlet } from "react-router-dom";
import axios from "axios";
import Sidebar from "../admin/Sidebar";
import { API_BASE_URL } from "../Constants";

/**
 * Only renders the admin console for admins. The API enforces the same rule on every
 * /api/admin route; this guard just keeps other users out of an unusable screen.
 */
const AdminLayout = () => {
  const [state, setState] = useState("checking"); // checking | admin | denied

  useEffect(() => {
    axios
      .get(`${API_BASE_URL}api/session-user`, { withCredentials: true })
      .then((res) => setState(res.data?.is_admin ? "admin" : "denied"))
      .catch(() => setState("denied"));
  }, []);

  if (state === "checking") {
    return <div className="p-6 text-center">Checking access...</div>;
  }
  if (state === "denied") {
    return <Navigate to="/signin" replace />;
  }

  return (
    <div className="flex">
      <Sidebar />
      <div className="flex-1 p-6">
        <Outlet />
      </div>
    </div>
  );
};

export default AdminLayout;

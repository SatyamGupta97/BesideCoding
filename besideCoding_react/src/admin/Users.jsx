import React, { useEffect, useState } from 'react';
import axios from 'axios';
import { API_BASE_URL } from '../Constants';

const Users = () => {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [busyId, setBusyId] = useState(null);

  useEffect(() => {
    axios.get(`${API_BASE_URL}api/admin/users`, { withCredentials: true })
      .then((res) => setUsers(Array.isArray(res.data) ? res.data : []))
      .catch((err) => setError(err.response?.data?.message || err.message))
      .finally(() => setLoading(false));
  }, []);

  const setStatus = async (user, status) => {
    if (status === 'banned' && !window.confirm(`Ban ${user.email}? They will be signed out immediately.`)) return;
    setBusyId(user.id);
    try {
      const res = await axios.put(`${API_BASE_URL}api/admin/users/${user.id}/status`, { status }, { withCredentials: true });
      setUsers((prev) => prev.map((u) => (u.id === user.id ? res.data : u)));
    } catch (err) {
      alert(err.response?.data?.message || 'Could not update the user.');
    } finally {
      setBusyId(null);
    }
  };

  if (loading) {
    return <div className="p-6 text-center">Loading users...</div>;
  }

  if (error) {
    return <div className="p-6 text-center text-red-500">Error: {error}</div>;
  }

  return (
    <div className="p-6">
      <h2 className="text-xl font-semibold mb-4">Users</h2>
      {users.length === 0 ? (
        <p>No users found.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="min-w-full table-auto border">
            <thead>
              <tr className="bg-gray-200 text-left">
                <th className="p-2 border">ID</th>
                <th className="p-2 border">Name</th>
                <th className="p-2 border">Email</th>
                <th className="p-2 border">Role</th>
                <th className="p-2 border">Status</th>
                <th className="p-2 border">Actions</th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className="border-t">
                  <td className="p-2 border">{u.id}</td>
                  <td className="p-2 border">{u.name}</td>
                  <td className="p-2 border">{u.email}</td>
                  <td className="p-2 border">{u.admin ? 'Admin' : 'User'}</td>
                  <td className="p-2 border">{u.status || 'N/A'}</td>
                  <td className="p-2 border">
                    {u.status === 'banned' ? (
                      <button disabled={busyId === u.id} onClick={() => setStatus(u, 'active')} className="text-green-700 hover:underline disabled:opacity-50">
                        Unban
                      </button>
                    ) : (
                      <button disabled={busyId === u.id} onClick={() => setStatus(u, 'banned')} className="text-red-600 hover:underline disabled:opacity-50">
                        Ban
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default Users;

import React, { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import { API_BASE_URL, parseServerDate } from '../Constants';

const QUEUES = [
  { status: 'Need_Approval', label: 'Awaiting approval' },
  { status: 'Reported', label: 'Reported by users' },
  { status: 'Edit_Required', label: 'Edits requested' },
  { status: 'Hold', label: 'On hold' },
];

const ACTIONS = [
  { status: 'Live', label: 'Approve', className: 'bg-green-600 hover:bg-green-700' },
  { status: 'Edit_Required', label: 'Request edits', className: 'bg-amber-500 hover:bg-amber-600' },
  { status: 'Hold', label: 'Hold', className: 'bg-gray-600 hover:bg-gray-700' },
];

/** Review queue for contributed problems: nothing reaches the public list until approved here. */
function Reports() {
  const [queue, setQueue] = useState('Need_Approval');
  const [problems, setProblems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = queue === 'Reported'
        ? await axios.get(`${API_BASE_URL}api/admin/problems/reported`, { withCredentials: true })
        : await axios.get(`${API_BASE_URL}api/admin/problems`, { params: { status: queue }, withCredentials: true });
      setProblems(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(err.response?.data?.message || 'Could not load the review queue.');
    } finally {
      setLoading(false);
    }
  }, [queue]);

  useEffect(() => {
    load();
  }, [load]);

  const setStatus = async (problem, status) => {
    try {
      await axios.put(`${API_BASE_URL}api/admin/problems/${problem.id}/status`, { status }, { withCredentials: true });
      setProblems((prev) => prev.filter((p) => p.id !== problem.id));
    } catch (err) {
      alert(err.response?.data?.message || 'Could not update the problem.');
    }
  };

  return (
    <div className="p-6">
      <h1 className="text-2xl font-bold mb-4">Problem Review</h1>
      <div className="flex gap-2 mb-6">
        {QUEUES.map((q) => (
          <button
            key={q.status}
            onClick={() => setQueue(q.status)}
            className={`px-4 py-2 rounded-lg text-sm font-medium ${queue === q.status ? 'bg-indigo-600 text-white' : 'bg-gray-100 text-gray-700 hover:bg-gray-200'}`}
          >
            {q.label}
          </button>
        ))}
      </div>

      {loading ? (
        <p className="text-gray-500">Loading...</p>
      ) : error ? (
        <p className="text-red-600">{error}</p>
      ) : problems.length === 0 ? (
        <p className="text-gray-500">Nothing in this queue.</p>
      ) : (
        <div className="space-y-4">
          {problems.map((p) => (
            <div key={p.id} className="border border-gray-200 rounded-xl p-5 bg-white shadow-sm">
              <div className="flex justify-between items-start gap-4">
                <div>
                  <h3 className="text-lg font-semibold">#{p.id} {p.title}</h3>
                  <p className="text-xs text-gray-500 mt-1">
                    {[p.problemType, p.difficulty, p.category, p.subCategory, p.company].filter(Boolean).join(' · ')}
                    {p.createdAt ? ` · submitted ${parseServerDate(p.createdAt)?.toLocaleDateString()}` : ''}
                    {p.reports > 0 ? ` · ${p.reports} report(s)` : ''}
                  </p>
                </div>
                <div className="flex gap-2 shrink-0">
                  {ACTIONS.filter((a) => a.status !== queue).map((a) => (
                    <button key={a.status} onClick={() => setStatus(p, a.status)} className={`${a.className} text-white text-sm px-3 py-1.5 rounded-lg`}>
                      {a.label}
                    </button>
                  ))}
                </div>
              </div>
              <pre className="whitespace-pre-wrap text-sm text-gray-700 mt-3 bg-gray-50 rounded p-3">{p.description}</pre>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

export default Reports;

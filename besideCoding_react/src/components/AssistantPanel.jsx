import React, { useEffect, useRef, useState } from "react";
import ReactMarkdown from "react-markdown";
import { API_BASE_URL } from "../Constants";

// Dark-theme styling for the assistant's Markdown. Raw HTML from the model is never rendered.
const MARKDOWN_COMPONENTS = {
  p: (props) => <p className="mb-2 last:mb-0" {...props} />,
  ol: (props) => <ol className="mb-2 ml-5 list-decimal space-y-1 last:mb-0" {...props} />,
  ul: (props) => <ul className="mb-2 ml-5 list-disc space-y-1 last:mb-0" {...props} />,
  li: (props) => <li className="pl-1" {...props} />,
  strong: (props) => <strong className="font-semibold text-white" {...props} />,
  em: (props) => <em className="italic text-neutral-200" {...props} />,
  a: (props) => <a className="text-[#4cc764] underline" target="_blank" rel="noreferrer" {...props} />,
  h1: (props) => <p className="mb-1 font-semibold text-white" {...props} />,
  h2: (props) => <p className="mb-1 font-semibold text-white" {...props} />,
  h3: (props) => <p className="mb-1 font-semibold text-white" {...props} />,
  code: ({ className, children, ...props }) =>
    className ? (
      <code className={`${className} block`} {...props}>{children}</code>
    ) : (
      <code className="rounded bg-neutral-800 px-1 py-0.5 font-mono text-[12px] text-amber-200" {...props}>{children}</code>
    ),
  pre: (props) => <pre className="mb-2 overflow-x-auto rounded bg-neutral-900 p-2 font-mono text-[12px] last:mb-0" {...props} />,
};

const Markdown = ({ text }) => <ReactMarkdown components={MARKDOWN_COMPONENTS}>{text}</ReactMarkdown>;

const SITE_SUGGESTIONS = [
  "How do I edit my profile?",
  "How do I change my avatar?",
  "How do contests work?",
];

const TOOL_LABELS = {
  search_help: "Searching the help pages...",
  get_open_problem: "Reading the problem...",
  get_my_progress: "Checking your progress...",
  list_contests: "Looking up contests...",
};

const PROBLEM_SUGGESTIONS = [
  "What is this problem asking?",
  "Give me a hint",
  "How do I submit an answer?",
];

const ACTION_RESULT_STYLE = {
  EXECUTED: "text-green-300",
  FAILED: "text-red-300",
  REJECTED: "text-neutral-400",
};

/**
 * Approve / Reject card for a write the assistant proposed. Nothing happens on the server until
 * the user clicks Approve; the server re-checks ownership, expiry and single use.
 */
const ApprovalCard = ({ action, onDecision }) => {
  const [busy, setBusy] = useState(false);
  const decided = action.status && action.status !== "PENDING";
  const details = action.details || {};

  const decide = async (verb) => {
    setBusy(true);
    try {
      const res = await fetch(`${API_BASE_URL}api/assistant/actions/${action.id}/${verb}`, {
        method: "POST",
        credentials: "include",
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        onDecision({ ...action, ...data });
      } else {
        onDecision({ ...action, status: "FAILED", result: data.message || `Request failed (${res.status})` });
      }
    } catch {
      onDecision({ ...action, status: "FAILED", result: "Could not reach the server." });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="mr-4 rounded-lg border border-amber-600/60 bg-amber-900/10 px-3 py-2 text-[13px]">
      <p className="text-[11px] font-semibold uppercase tracking-wide text-amber-300">Needs your approval</p>
      <p className="mt-1 text-neutral-100">{action.summary}</p>
      {action.type === "POST_DISCUSSION" && (
        <div className="mt-2 rounded border border-neutral-700 bg-[#1e1e1e] p-2 text-[12px] text-neutral-300">
          <p className="font-semibold text-neutral-100">{details.title}</p>
          <p className="mt-1 whitespace-pre-wrap">{details.description}</p>
        </div>
      )}
      {decided ? (
        <p className={`mt-2 text-[12px] ${ACTION_RESULT_STYLE[action.status] || "text-neutral-300"}`}>
          {action.status === "REJECTED" ? "Rejected. Nothing was changed." : action.result || action.status}
        </p>
      ) : (
        <div className="mt-2 flex gap-2">
          <button
            type="button"
            disabled={busy}
            onClick={() => decide("approve")}
            className="rounded bg-[#34ad48] px-3 py-1 text-xs font-semibold text-white hover:bg-[#2c9440] disabled:opacity-50"
          >
            Approve
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => decide("reject")}
            className="rounded border border-neutral-600 px-3 py-1 text-xs text-neutral-200 hover:bg-neutral-700 disabled:opacity-50"
          >
            Reject
          </button>
        </div>
      )}
    </div>
  );
};

function parseEvent(rawBlock) {
  let event = "message";
  const dataLines = [];
  for (const line of rawBlock.split("\n")) {
    if (line.startsWith("event:")) {
      event = line.slice(6).trim();
    } else if (line.startsWith("data:")) {
      // Per the SSE spec only ONE optional space after "data:" is dropped; trimming more
      // would delete the spaces between streamed words.
      const value = line.slice(5);
      dataLines.push(value.startsWith(" ") ? value.slice(1) : value);
    }
  }
  return { event, data: dataLines.join("\n") };
}

/**
 * "Ask Beside" chat panel. The conversation lives in component state and the last few turns
 * are sent with every request, so the backend stays stateless.
 */
const AssistantPanel = ({ problemId = null }) => {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState("");
  const [streamText, setStreamText] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [meta, setMeta] = useState(null);
  const [configured, setConfigured] = useState(true);
  const [toolStatus, setToolStatus] = useState("");
  const abortRef = useRef(null);
  const scrollRef = useRef(null);
  const inputRef = useRef(null);

  useEffect(() => {
    let cancelled = false;
    fetch(`${API_BASE_URL}api/assistant/status`, { credentials: "include" })
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (!cancelled && data) {
          setConfigured(Boolean(data.configured));
        }
      })
      .catch(() => {
        if (!cancelled) setConfigured(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!open) return;
    inputRef.current?.focus();
    // Show cards that are still waiting, e.g. after a page reload.
    fetch(`${API_BASE_URL}api/assistant/actions/pending`, { credentials: "include" })
      .then((res) => (res.ok ? res.json() : []))
      .then((pending) => {
        if (!Array.isArray(pending) || pending.length === 0) return;
        setMessages((prev) => {
          const shown = new Set(prev.filter((m) => m.action).map((m) => m.action.id));
          const missing = pending.filter((a) => !shown.has(a.id)).map((action) => ({ role: "action", action }));
          return missing.length ? [...prev, ...missing] : prev;
        });
      })
      .catch(() => {});
  }, [open]);

  const updateAction = (updated) => {
    setMessages((prev) => prev.map((m) => (m.action && m.action.id === updated.id ? { ...m, action: updated } : m)));
  };

  useEffect(() => {
    const node = scrollRef.current;
    if (node) {
      node.scrollTop = node.scrollHeight;
    }
  }, [messages, streamText, open]);

  useEffect(() => () => abortRef.current?.abort(), []);

  const suggestions = problemId ? PROBLEM_SUGGESTIONS : SITE_SUGGESTIONS;

  const send = async (rawText) => {
    const text = (rawText ?? input).trim();
    if (!text || busy) return;

    const history = messages
      .filter((item) => item.role !== "action")
      .slice(-8)
      .map((item) => ({
        role: item.role === "user" ? "user" : "assistant",
        content: item.content,
      }));

    setMessages((prev) => [...prev, { role: "user", content: text }]);
    setInput("");
    setError("");
    setStreamText("");
    setToolStatus("");
    setBusy(true);

    const controller = new AbortController();
    abortRef.current = controller;
    let collected = "";
    let gotOutcome = false; // an answer, a card, a refusal or an error

    try {
      const res = await fetch(`${API_BASE_URL}api/assistant/chat`, {
        method: "POST",
        credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ message: text, problemId, history }),
        signal: controller.signal,
      });

      if (res.status === 401) {
        throw new Error("Please sign in again to use Ask Beside.");
      }
      if (!res.ok || !res.body) {
        let message = `Request failed (${res.status})`;
        try {
          const data = await res.json();
          message = data.message || message;
        } catch {
          // keep the status message
        }
        throw new Error(message);
      }

      const reader = res.body.getReader();
      const decoder = new TextDecoder();
      let buffer = "";

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;

        buffer += decoder.decode(value, { stream: true });
        const blocks = buffer.split("\n\n");
        buffer = blocks.pop() ?? "";

        for (const block of blocks) {
          if (!block.trim()) continue;
          const { event, data } = parseEvent(block);
          if (!data) continue;

          let payload = data;
          try {
            payload = JSON.parse(data);
          } catch {
            // plain text payload
          }

          if (event !== "meta" && event !== "tool") gotOutcome = true;
          if (event === "meta" && payload && typeof payload === "object") {
            setMeta(payload);
          } else if (event === "approval" && payload && typeof payload === "object") {
            setMessages((prev) => [...prev, { role: "action", action: payload }]);
          } else if (event === "tool" && payload && typeof payload === "object") {
            setToolStatus(TOOL_LABELS[payload.name] || "Working...");
          } else if (event === "token") {
            setToolStatus("");
            collected += payload;
            setStreamText(collected);
          } else if (event === "blocked" && payload && typeof payload === "object") {
            setMessages((prev) => [...prev, { role: "assistant", content: payload.message }]);
            setMeta((prevMeta) => ({ ...(prevMeta || {}), locked: true }));
          } else if (event === "error" && payload && typeof payload === "object") {
            setError(payload.message || "The assistant could not answer.");
          }
        }
      }
    } catch (err) {
      if (err.name !== "AbortError") {
        gotOutcome = true;
        setError(err.message || "The assistant could not answer.");
      }
    } finally {
      if (!gotOutcome && !controller.signal.aborted) {
        setError("The assistant didn't return an answer. Please try again.");
      }
      if (collected.trim()) {
        setMessages((prev) => [...prev, { role: "assistant", content: collected }]);
      }
      setStreamText("");
      setToolStatus("");
      setBusy(false);
      abortRef.current = null;
    }
  };

  const handleKeyDown = (event) => {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      send();
    }
  };

  const close = () => {
    abortRef.current?.abort();
    setOpen(false);
  };

  if (!open) {
    return (
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="fixed bottom-5 right-5 z-40 flex items-center gap-2 rounded-full bg-[#34ad48] px-4 py-2.5 text-sm font-semibold text-white shadow-lg transition hover:bg-[#2c9440]"
        aria-label="Open Ask Beside"
      >
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
          <path strokeLinecap="round" strokeLinejoin="round" d="M8 10h.01M12 10h.01M16 10h.01M21 12a8 8 0 0 1-8 8H7l-4 3v-5.5A8 8 0 1 1 21 12Z" />
        </svg>
        Ask Beside
      </button>
    );
  }

  return (
    <div className="fixed bottom-5 right-5 z-40 flex w-[380px] max-w-[calc(100vw-2rem)] flex-col overflow-hidden rounded-xl border border-neutral-700 bg-[#1e1e1e] text-white shadow-2xl">
      <div className="flex items-center justify-between border-b border-neutral-700 bg-[#2d2d2d] px-4 py-2.5">
        <div className="min-w-0">
          <p className="text-sm font-semibold">Ask Beside</p>
          <p className="truncate text-[11px] text-neutral-400">
            {meta?.locked
              ? "Contest lock: site questions only"
              : meta?.problemTitle
                ? `About: ${meta.problemTitle}`
                : problemId
                  ? "Site help and problem hints"
                  : "Site help"}
          </p>
        </div>
        <button
          type="button"
          onClick={close}
          className="rounded p-1 text-neutral-400 transition hover:bg-neutral-700 hover:text-white"
          aria-label="Close Ask Beside"
        >
          <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="h-4 w-4">
            <path strokeLinecap="round" strokeLinejoin="round" d="M6 6l12 12M18 6L6 18" />
          </svg>
        </button>
      </div>

      <div ref={scrollRef} className="flex max-h-[55vh] min-h-[240px] flex-col gap-3 overflow-y-auto px-3 py-3">
        {messages.length === 0 && !streamText && (
          <div className="space-y-3">
            <p className="text-xs text-neutral-400">
              {problemId
                ? "Ask about this problem, or about how the site works."
                : "Ask about how to use besideCoding."}
            </p>
            {!configured && (
              <p className="rounded border border-yellow-700/60 bg-yellow-900/20 p-2 text-[11px] text-yellow-300">
                The assistant is not configured on this server yet.
              </p>
            )}
            <div className="flex flex-col gap-1.5">
              {suggestions.map((suggestion) => (
                <button
                  key={suggestion}
                  type="button"
                  onClick={() => send(suggestion)}
                  disabled={busy || !configured}
                  className="rounded-md border border-neutral-700 bg-[#252526] px-3 py-2 text-left text-xs text-neutral-300 transition hover:border-neutral-500 hover:text-white disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {suggestion}
                </button>
              ))}
            </div>
          </div>
        )}

        {messages.map((message, index) => message.role === "action" ? (
          <ApprovalCard key={`action-${message.action.id}`} action={message.action} onDecision={updateAction} />
        ) : (
          <div
            key={`${message.role}-${index}`}
            className={`rounded-lg px-3 py-2 text-[13px] leading-relaxed ${
              message.role === "user"
                ? "ml-8 whitespace-pre-wrap bg-[#34ad48]/20 border border-[#34ad48]/40"
                : "mr-4 bg-[#252526] border border-neutral-700 text-neutral-200"
            }`}
          >
            {message.role === "user" ? message.content : <Markdown text={message.content} />}
          </div>
        ))}

        {streamText && (
          <div className="mr-4 rounded-lg border border-neutral-700 bg-[#252526] px-3 py-2 text-[13px] leading-relaxed text-neutral-200">
            <Markdown text={streamText} />
            <span className="ml-0.5 inline-block h-3 w-1 animate-pulse bg-neutral-400 align-text-bottom" />
          </div>
        )}

        {busy && !streamText && (
          <p className="text-xs text-neutral-500">{toolStatus || "Thinking..."}</p>
        )}

        {error && (
          <p className="rounded border border-red-800/60 bg-red-900/20 px-2 py-1.5 text-[11px] text-red-300">
            {error}
          </p>
        )}
      </div>

      <div className="border-t border-neutral-700 p-2">
        <div className="flex items-end gap-2">
          <textarea
            ref={inputRef}
            rows={2}
            value={input}
            onChange={(event) => setInput(event.target.value)}
            onKeyDown={handleKeyDown}
            placeholder={configured ? "Ask a question..." : "Assistant not configured"}
            disabled={busy || !configured}
            className="max-h-28 min-h-[44px] flex-1 resize-none rounded-md border border-neutral-700 bg-[#252526] px-3 py-2 text-[13px] text-white placeholder-neutral-500 outline-none focus:border-[#34ad48] disabled:opacity-60"
          />
          <button
            type="button"
            onClick={() => send()}
            disabled={busy || !configured || !input.trim()}
            className="rounded-md bg-[#34ad48] px-3 py-2 text-xs font-semibold text-white transition hover:bg-[#2c9440] disabled:cursor-not-allowed disabled:bg-neutral-700 disabled:text-neutral-400"
          >
            Send
          </button>
        </div>
        <p className="mt-1 text-[10px] text-neutral-500">
          Hints are unavailable for problems in a live contest.
        </p>
      </div>
    </div>
  );
};

export default AssistantPanel;

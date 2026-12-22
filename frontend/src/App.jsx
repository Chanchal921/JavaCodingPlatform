import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import Editor from "@monaco-editor/react";

const API_BASE = "/api";

async function requestJson(path, options) {
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: {
      Accept: "application/json",
      ...(options?.body ? { "Content-Type": "application/json" } : {}),
      ...options?.headers,
    },
  });
  const text = await response.text();
  let payload;
  try {
    payload = text ? JSON.parse(text) : null;
  } catch {
    throw new Error(`The server returned an invalid response (${response.status}).`);
  }
  if (!response.ok) {
    const error = new Error(payload?.message || payload?.error || `Request failed (${response.status}).`);
    error.status = response.status;
    throw error;
  }
  return payload;
}

function normalizeQuestions(payload) {
  if (Array.isArray(payload)) return payload;
  if (Array.isArray(payload?.questions)) return payload.questions;
  throw new Error("The questions endpoint returned an unexpected response.");
}

function difficultyClass(difficulty) {
  return String(difficulty || "unknown").toLowerCase();
}

function formatJavaIndentation(source) {
  if (source.includes('"""')) return source;
  let indent = 0;
  let inBlockComment = false;
  const formatted = [];

  for (const line of source.split("\n")) {
    const text = line.trim();
    if (!text) {
      formatted.push("");
      continue;
    }

    const leadingClosers = text.match(/^}+/)?.[0].length ?? 0;
    formatted.push(`${" ".repeat(Math.max(0, indent - leadingClosers) * 4)}${text}`);

    let delta = 0;
    for (let index = 0; index < text.length; index += 1) {
      const current = text[index];
      const next = text[index + 1];

      if (inBlockComment) {
        if (current === "*" && next === "/") {
          inBlockComment = false;
          index += 1;
        }
        continue;
      }
      if (current === "/" && next === "/") break;
      if (current === "/" && next === "*") {
        inBlockComment = true;
        index += 1;
        continue;
      }
      if (current === '"' || current === "'") {
        const quote = current;
        while (++index < text.length) {
          if (text[index] === "\\") index += 1;
          else if (text[index] === quote) break;
        }
        continue;
      }
      if (current === "{") delta += 1;
      if (current === "}") delta -= 1;
    }
    indent = Math.max(0, indent + delta);
  }
  return formatted.join("\n");
}

function StatusPill({ value }) {
  if (value == null || value === "") return <span className="muted">—</span>;
  const status = String(value);
  return <span className={`status-pill ${status.toLowerCase()}`}>{status}</span>;
}

function AuthScreen({ onAuthenticated, initialError }) {
  const [mode, setMode] = useState("register");
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(initialError || "");

  const submit = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const user = await requestJson(`/auth/${mode}`, {
        method: "POST",
        body: JSON.stringify(mode === "register" ? { displayName, email, password } : { email, password }),
      });
      onAuthenticated(user);
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="auth-screen">
      <section className="auth-card">
        <a className="brand auth-brand" href="/" aria-label="CodeAssess home">
          <span className="brand-mark"><span /></span><span>CodeAssess</span>
        </a>
        <div className="auth-eyebrow">JAVA CODING ASSESSMENT</div>
        <h1>{mode === "register" ? "Create your account" : "Welcome back"}</h1>
        <p className="auth-intro">Your solutions, submissions and score are saved to your personal account.</p>
        <form onSubmit={submit} className="auth-form">
          {mode === "register" && (
            <label>
              Your name
              <input autoComplete="name" required maxLength={80} value={displayName}
                onChange={(event) => setDisplayName(event.target.value)} placeholder="e.g. Alex Morgan" />
            </label>
          )}
          <label>
            Email
            <input type="email" autoComplete="email" required maxLength={254} value={email}
              onChange={(event) => setEmail(event.target.value)} placeholder="you@example.com" />
          </label>
          <label>
            Password
            <input type="password" autoComplete={mode === "register" ? "new-password" : "current-password"}
              required minLength={mode === "register" ? 8 : undefined} maxLength={72} value={password}
              onChange={(event) => setPassword(event.target.value)}
              placeholder={mode === "register" ? "At least 8 characters" : "Your password"} />
          </label>
          {error && <div className="auth-error" role="alert">{error}</div>}
          <button className="auth-submit" type="submit" disabled={busy}>
            {busy ? "Please wait…" : mode === "register" ? "Create account" : "Log in"}
          </button>
        </form>
        <p className="auth-switch">
          {mode === "register" ? "Already have an account?" : "New to CodeAssess?"}
          <button type="button" onClick={() => { setMode(mode === "register" ? "login" : "register"); setError(""); }}>
            {mode === "register" ? "Log in" : "Create an account"}
          </button>
        </p>
      </section>
    </main>
  );
}

function ResultPanel({ tab, onTabChange, runResult, submitResult, activity, error }) {
  const active = tab === "submission" ? submitResult : runResult;
  const hasResult = Boolean(active);

  return (
    <section className="results-panel" aria-live="polite">
      <div className="results-heading">
        <div className="result-tabs" role="tablist" aria-label="Execution results">
          <button
            className={tab === "run" ? "result-tab active" : "result-tab"}
            onClick={() => onTabChange("run")}
            role="tab"
            aria-selected={tab === "run"}
          >
            <span className="terminal-mark">&gt;_</span> Run output
          </button>
          <button
            className={tab === "submission" ? "result-tab active" : "result-tab"}
            onClick={() => onTabChange("submission")}
            role="tab"
            aria-selected={tab === "submission"}
          >
            Submission
          </button>
        </div>
        {active && (
          <div className="result-summary">
            {tab === "run" ? (
              <>
                <span>Compile <StatusPill value={active.compilationStatus} /></span>
                <span>Execute <StatusPill value={active.executionStatus} /></span>
                <span>{active.executionTimeMs ?? "—"} ms</span>
              </>
            ) : (
              <>
                <span><StatusPill value={active.status} /></span>
                <span>{active.passedTestCases ?? 0}/{active.totalTestCases ?? 0} passed</span>
                <span>{active.executionTimeMs ?? "—"} ms</span>
              </>
            )}
          </div>
        )}
      </div>

      <div className="results-content">
        {activity && (
          <div className="activity-message">
            <span className="spinner" /> {activity}
          </div>
        )}
        {error && <div className="error-message"><strong>Request failed</strong><span>{error}</span></div>}
        {!activity && !error && !hasResult && (
          <div className="empty-output">
            <span className="output-icon">⌘</span>
            <strong>Your output will appear here</strong>
            <span>Run your code to see execution details.</span>
          </div>
        )}
        {!activity && !error && hasResult && tab === "run" && (
          <div className="output-details">
            <div className="output-meta">
              <span>Exit code <strong>{active.exitCode ?? "—"}</strong></span>
              <span>Execution <strong>{active.executionTimeMs ?? "—"} ms</strong></span>
            </div>
            <div className="output-stream">
              <div className="stream-label">STDOUT</div>
              <pre>{active.stdout || <span className="empty-stream">No output</span>}</pre>
            </div>
            {active.stderr && (
              <div className="output-stream stderr-stream">
                <div className="stream-label">STDERR</div>
                <pre>{active.stderr}</pre>
              </div>
            )}
          </div>
        )}
        {!activity && !error && hasResult && tab === "submission" && (
          <div className="submission-details">
            <div className={`submission-confirmation ${active.status === "ACCEPTED" ? "accepted" : ""}`}>
              <strong>{active.status === "ACCEPTED" ? "Solution accepted" : "Submission recorded"}</strong>
              <span>Submission #{active.id} has been saved to your account.</span>
            </div>
            <div className="output-meta">
              <span>Submission <strong>{active.id ?? "—"}</strong></span>
              <span>Passed <strong>{active.passedTestCases ?? 0}/{active.totalTestCases ?? 0}</strong></span>
              <span>Failed <strong>{active.failedTestCases ?? 0}</strong></span>
              <span>Compile <StatusPill value={active.compilationStatus} /></span>
              <span>Execute <StatusPill value={active.executionStatus} /></span>
            </div>
            <div className="test-list">
              {(active.results || []).map((result, index) => (
                <article className="test-result" key={`${result.testCaseNumber ?? index}-${index}`}>
                  <div className="test-result-heading">
                    <span>Test case {result.testCaseNumber ?? index + 1}</span>
                    <StatusPill value={result.status} />
                  </div>
                  {result.stdout && <pre className="test-stream">{result.stdout}</pre>}
                  {result.stderr && <pre className="test-stream stderr-stream">{result.stderr}</pre>}
                </article>
              ))}
              {(!active.results || active.results.length === 0) && (
                <p className="muted">No per-test results were returned.</p>
              )}
            </div>
          </div>
        )}
      </div>
    </section>
  );
}

export default function App() {
  const [questions, setQuestions] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [question, setQuestion] = useState(null);
  const [sourceByQuestion, setSourceByQuestion] = useState({});
  const [loadingList, setLoadingList] = useState(true);
  const [loadingQuestion, setLoadingQuestion] = useState(false);
  const [loadError, setLoadError] = useState("");
  const [actionError, setActionError] = useState("");
  const [activity, setActivity] = useState("");
  const [runResult, setRunResult] = useState(null);
  const [submitResult, setSubmitResult] = useState(null);
  const [resultTab, setResultTab] = useState("run");
  const [mobilePane, setMobilePane] = useState("problem");
  const [user, setUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [progress, setProgress] = useState(null);
  const [progressOpen, setProgressOpen] = useState(false);
  const [progressError, setProgressError] = useState("");
  const editorRef = useRef(null);

  useEffect(() => {
    let active = true;
    requestJson("/auth/me")
      .then((profile) => {
        if (active) setUser(profile);
      })
      .catch((error) => {
        if (active && error.status !== 401) setProgressError(error.message);
      })
      .finally(() => {
        if (active) setAuthLoading(false);
      });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!user) return undefined;
    let active = true;
    setLoadingList(true);
    requestJson("/questions")
      .then((payload) => {
        const items = normalizeQuestions(payload);
        if (!active) return;
        setQuestions(items);
        if (items.length) setSelectedId(items[0].id);
      })
      .catch((error) => {
        if (active) setLoadError(error.message);
      })
      .finally(() => {
        if (active) setLoadingList(false);
      });
    return () => { active = false; };
  }, [user]);

  useEffect(() => {
    setSourceByQuestion({});
    setRunResult(null);
    setSubmitResult(null);
    setResultTab("run");
  }, [user?.id]);

  const refreshProgress = useCallback(async () => {
    if (!user) return;
    setProgressError("");
    try {
      setProgress(await requestJson("/me/progress"));
    } catch (error) {
      setProgressError(error.message);
      if (error.status === 401) setUser(null);
    }
  }, [user]);

  useEffect(() => {
    refreshProgress();
  }, [refreshProgress]);

  useEffect(() => {
    if (selectedId == null) {
      setQuestion(null);
      return undefined;
    }
    let active = true;
    setLoadingQuestion(true);
    setQuestion(null);
    setLoadError("");
    setActionError("");
    setRunResult(null);
    setSubmitResult(null);
    requestJson(`/questions/${encodeURIComponent(selectedId)}`)
      .then((data) => {
        if (!active) return;
        setQuestion(data);
        setSourceByQuestion((existing) => ({
          ...existing,
          [data.id]: existing[data.id] ?? data.starterCode ?? "",
        }));
      })
      .catch((error) => {
        if (active) setLoadError(error.message);
      })
      .finally(() => {
        if (active) setLoadingQuestion(false);
      });
    return () => { active = false; };
  }, [selectedId]);

  const currentIndex = questions.findIndex((item) => item.id === selectedId);
  const sourceCode = question ? sourceByQuestion[question.id] ?? question.starterCode ?? "" : "";
  const canAct = Boolean(question) && !activity && !loadingQuestion;

  const changeQuestion = useCallback((id) => {
    setSelectedId(id);
    setMobilePane("problem");
  }, []);

  const navigateQuestion = (offset) => {
    const next = currentIndex + offset;
    if (next >= 0 && next < questions.length) changeQuestion(questions[next].id);
  };

  const execute = async (mode) => {
    if (!question || activity) return;
    setActionError("");
    setRunResult(null);
    setSubmitResult(null);
    setResultTab(mode);
    setActivity(mode === "run" ? "Running your code…" : "Submitting solution…");
    try {
      const result = await requestJson(`/code/${mode}`, {
        method: "POST",
        body: JSON.stringify({ questionId: question.id, sourceCode }),
      });
      if (mode === "run") setRunResult(result);
      else {
        setSubmitResult(result);
        await refreshProgress();
      }
    } catch (error) {
      if (error.status === 401) {
        setUser(null);
        return;
      }
      setActionError(error.message);
    } finally {
      setActivity("");
    }
  };

  const editorOptions = useMemo(() => ({
    minimap: { enabled: false },
    fontSize: 14,
    fontFamily: "'JetBrains Mono', 'Cascadia Code', Consolas, monospace",
    lineHeight: 23,
    padding: { top: 18 },
    scrollBeyondLastLine: false,
    automaticLayout: true,
    roundedSelection: false,
    renderLineHighlight: "all",
    cursorBlinking: "smooth",
    smoothScrolling: true,
    tabSize: 4,
    autoIndent: "full",
    insertSpaces: true,
    formatOnPaste: true,
    wordWrap: "on",
    glyphMargin: false,
    folding: true,
    lineNumbersMinChars: 3,
  }), []);

  const handleEditorChange = (value) => {
    if (!question) return;
    setSourceByQuestion((existing) => ({ ...existing, [question.id]: value ?? "" }));
  };

  const resetCode = () => {
    if (!question) return;
    setSourceByQuestion((existing) => ({ ...existing, [question.id]: question.starterCode ?? "" }));
  };

  const formatCode = () => {
    if (!question) return;
    setSourceByQuestion((existing) => ({
      ...existing,
      [question.id]: formatJavaIndentation(existing[question.id] ?? question.starterCode ?? ""),
    }));
    editorRef.current?.focus();
  };

  const signOut = async () => {
    try {
      await requestJson("/auth/logout", { method: "POST" });
      setUser(null);
      setProgress(null);
      setProgressOpen(false);
      setQuestions([]);
      setQuestion(null);
      setSelectedId(null);
    } catch (error) {
      if (error.status === 401) setUser(null);
      else setProgressError(error.message);
    }
  };

  if (authLoading) {
    return <main className="auth-screen"><div className="auth-loading"><span className="spinner" /> Checking your account…</div></main>;
  }
  if (!user) {
    return <AuthScreen initialError={progressError} onAuthenticated={(authenticatedUser) => {
      setProgressError("");
      setUser(authenticatedUser);
    }} />;
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="/" aria-label="CodeAssess home">
          <span className="brand-mark"><span /></span>
          <span>CodeAssess</span>
        </a>
        <div className="assessment-label"><span className="live-dot" /> Java coding assessment</div>
        <div className="topbar-right">
          <button className="score-button" onClick={() => { setProgressOpen(true); refreshProgress(); }}>
            Score <strong>{progress ? `${progress.score}/${progress.maxScore}` : "—/100"}</strong>
          </button>
          <span className="language-chip"><span className="java-cup">♨</span> Java</span>
          <div className="account-menu">
            <span className="account-name">{user.displayName}</span>
            <span className="avatar" aria-label={user.displayName}>
              {user.displayName.trim().charAt(0).toUpperCase()}
            </span>
            <button className="logout-button" onClick={signOut}>Log out</button>
          </div>
        </div>
      </header>

      <div className="workspace">
        <aside className="question-sidebar">
          <div className="sidebar-title">
            <div>
              <span className="eyebrow">ASSESSMENT</span>
              <h1>Problems</h1>
            </div>
            <span className="question-count">{questions.length.toString().padStart(2, "0")}</span>
          </div>
          <div className="question-list">
            {loadingList && <div className="sidebar-state"><span className="spinner" /> Loading problems…</div>}
            {!loadingList && !loadError && questions.map((item, index) => (
              <button
                className={`question-nav ${selectedId === item.id ? "selected" : ""}`}
                key={item.id}
                onClick={() => changeQuestion(item.id)}
                aria-current={selectedId === item.id ? "page" : undefined}
              >
                <span className="question-number">{String(index + 1).padStart(2, "0")}</span>
                <span className="question-nav-copy">
                  <span className="question-nav-title">{item.title || `Question ${index + 1}`}</span>
                  <span className={`difficulty ${difficultyClass(item.difficulty)}`}>{item.difficulty || "—"}</span>
                </span>
                {selectedId === item.id && <span className="selected-indicator" />}
              </button>
            ))}
            {!loadingList && !loadError && questions.length === 0 && (
              <div className="sidebar-state">No questions are available yet.</div>
            )}
          </div>
          <div className="sidebar-footer">
            <span className="footer-shield">✓</span>
            <span>Problems loaded from the assessment API</span>
          </div>
        </aside>

        <main className="main-workspace">
          <div className="mobile-pane-tabs">
            <button className={mobilePane === "problem" ? "active" : ""} onClick={() => setMobilePane("problem")}>Problem</button>
            <button className={mobilePane === "editor" ? "active" : ""} onClick={() => setMobilePane("editor")}>Code editor</button>
          </div>
          <section className={`problem-pane ${mobilePane === "problem" ? "mobile-visible" : ""}`}>
            <div className="pane-topline">
              <span>Problem</span>
              <div className="problem-navigation">
                <button onClick={() => navigateQuestion(-1)} disabled={currentIndex <= 0} aria-label="Previous question">←</button>
                <span>{questions.length ? `${String(currentIndex + 1).padStart(2, "0")} / ${String(questions.length).padStart(2, "0")}` : "— / —"}</span>
                <button onClick={() => navigateQuestion(1)} disabled={currentIndex < 0 || currentIndex >= questions.length - 1} aria-label="Next question">→</button>
              </div>
            </div>
            {loadError && (
              <div className="load-error">
                <strong>Couldn’t load this problem</strong>
                <span>{loadError}</span>
                <button onClick={() => window.location.reload()}>Retry</button>
              </div>
            )}
            {loadingQuestion && <div className="problem-loading"><span className="spinner" /> Loading question…</div>}
            {!loadingList && !loadingQuestion && !loadError && !question && (
              <div className="no-question"><span className="empty-symbol">∅</span><strong>No problem selected</strong><span>Choose a problem to get started.</span></div>
            )}
            {question && !loadingQuestion && (
              <article className="problem-content">
                <div className="problem-heading">
                  <div className="problem-title-line">
                    <h2>{question.title}</h2>
                    <span className={`difficulty ${difficultyClass(question.difficulty)}`}>{question.difficulty || "—"}</span>
                  </div>
                  <div className="problem-id">QUESTION {String(currentIndex + 1).padStart(2, "0")} <span>·</span> JAVA</div>
                </div>
                <div className="description">{question.description}</div>
                {question.inputFormat && <section className="statement-section"><h3>Input format</h3><p>{question.inputFormat}</p></section>}
                {question.outputFormat && <section className="statement-section"><h3>Output format</h3><p>{question.outputFormat}</p></section>}
                {question.constraints && <section className="statement-section"><h3>Constraints</h3><pre className="constraint-box">{question.constraints}</pre></section>}
                {(question.sampleInput != null || question.sampleOutput != null) && (
                  <section className="sample-section">
                    <h3>Sample</h3>
                    <div className="sample-grid">
                      <div className="sample-block">
                        <div className="sample-label"><span>INPUT</span><button onClick={() => navigator.clipboard?.writeText(question.sampleInput ?? "")} aria-label="Copy sample input">Copy</button></div>
                        <pre>{question.sampleInput ?? "No sample input provided."}</pre>
                      </div>
                      <div className="sample-block">
                        <div className="sample-label"><span>OUTPUT</span><button onClick={() => navigator.clipboard?.writeText(question.sampleOutput ?? "")} aria-label="Copy sample output">Copy</button></div>
                        <pre>{question.sampleOutput ?? "No sample output provided."}</pre>
                      </div>
                    </div>
                  </section>
                )}
              </article>
            )}
          </section>

          <section className={`editor-pane ${mobilePane === "editor" ? "mobile-visible" : ""}`}>
            <div className="editor-toolbar">
              <div className="editor-file"><span className="java-file-icon">J</span><span>Main.java</span><span className="file-dot" /></div>
              <div className="editor-toolbar-actions">
                <span className="editor-language">Java 17</span>
                <button className="icon-button" onClick={formatCode} disabled={!question} title="Format Java indentation" aria-label="Format Java indentation">Format</button>
                <button className="icon-button" onClick={resetCode} disabled={!question} title="Reset to starter code" aria-label="Reset to starter code">↺</button>
              </div>
            </div>
            <div className="editor-container">
              <Editor
                height="100%"
                language="java"
                theme="vs-dark"
                value={sourceCode}
                onChange={handleEditorChange}
                options={editorOptions}
                loading={<div className="editor-loading"><span className="spinner" /> Loading Java editor…</div>}
                onMount={(editor) => {
                  editorRef.current = editor;
                  editor.focus();
                }}
              />
              {!question && !loadingQuestion && <div className="editor-overlay">Select a problem to load its Java starter code.</div>}
            </div>
            <div className="editor-footer">
              <span><span className="status-dot" /> Java</span>
              <span>UTF-8</span>
              <span>Ln {sourceCode.split("\n").length}, Col 1</span>
            </div>
            <ResultPanel
              tab={resultTab}
              onTabChange={setResultTab}
              runResult={runResult}
              submitResult={submitResult}
              activity={activity}
              error={actionError}
            />
            <div className="action-bar">
              <span className="action-hint">Use sample input by default</span>
              <div className="action-buttons">
                <button className="run-button" onClick={() => execute("run")} disabled={!canAct}>
                  <span className="play-icon">▶</span> Run code
                </button>
                <button className="submit-button" onClick={() => execute("submit")} disabled={!canAct}>
                  Submit solution <span>↗</span>
                </button>
              </div>
            </div>
          </section>
        </main>
      </div>
      {progressOpen && (
        <div className="progress-backdrop" role="presentation" onClick={() => setProgressOpen(false)}>
          <section className="progress-dialog" role="dialog" aria-modal="true" aria-labelledby="progress-title"
            onClick={(event) => event.stopPropagation()}>
            <div className="progress-dialog-header">
              <div><span className="auth-eyebrow">YOUR ASSESSMENT</span><h2 id="progress-title">Score & progress</h2></div>
              <button className="progress-close" onClick={() => setProgressOpen(false)} aria-label="Close score panel">×</button>
            </div>
            {progressError && <div className="auth-error" role="alert">{progressError}</div>}
            {!progress && !progressError && <div className="progress-loading"><span className="spinner" /> Loading your progress…</div>}
            {progress && (
              <>
                <div className="score-overview">
                  <div className="score-value">{progress.score}<span>/{progress.maxScore}</span><small>POINTS</small></div>
                  <div className="score-stat"><strong>{progress.solvedQuestions}/{progress.totalQuestions}</strong><span>solved</span></div>
                  <div className="score-stat"><strong>{progress.totalSubmissions}</strong><span>submissions</span></div>
                </div>
                <div className="progress-question-list">
                  {progress.questions.map((item, index) => (
                    <article className="progress-question" key={item.questionId}>
                      <span className={`progress-check ${item.solved ? "solved" : ""}`}>{item.solved ? "✓" : String(index + 1).padStart(2, "0")}</span>
                      <div className="progress-question-copy"><strong>{item.title}</strong>
                        <span>{item.attempts} {item.attempts === 1 ? "submission" : "submissions"}
                          {item.latestStatus ? ` · Latest: ${item.latestStatus.replaceAll("_", " ")}` : " · Not attempted"}</span>
                      </div>
                      <span className={item.solved ? "progress-status solved-text" : "progress-status"}>
                        {item.solved ? "Solved · 20 pts" : `${item.bestPassedTests}/3 tests`}
                      </span>
                    </article>
                  ))}
                </div>
                <p className="score-note">Each solved problem earns 20 points. A problem is solved when a submission passes all three hidden tests.</p>
              </>
            )}
          </section>
        </div>
      )}
    </div>
  );
}

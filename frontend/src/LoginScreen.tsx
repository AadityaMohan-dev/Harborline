import { useState } from "react";
import type { FormEvent } from "react";
import { ApiError, api } from "./api";
import type { AuthUser } from "./types";

export default function LoginScreen({ onLogin }: { onLogin: (user: AuthUser) => void }) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      onLogin(await api.login(email.trim(), password));
    } catch (loginError) {
      setError(loginError instanceof ApiError
        ? loginError.message
        : "Sign-in failed. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card" aria-labelledby="login-title">
        <div className="auth-brand">harborline<small>FREIGHT OPERATIONS</small></div>
        <p className="eyebrow">SECURE WORKSPACE</p>
        <h1 id="login-title">Sign in</h1>
        <p className="page-subtitle">Use the account provided by your Harborline administrator.</p>
        <form className="auth-form" onSubmit={(event) => void submit(event)}>
          <label htmlFor="login-email">Email</label>
          <input
            id="login-email"
            type="email"
            autoComplete="username"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
            maxLength={254}
          />
          <label htmlFor="login-password">Password</label>
          <input
            id="login-password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
          {error && <div className="notice notice-error" role="alert">{error}</div>}
          <button className="button button-primary" type="submit" disabled={submitting}>
            {submitting ? "Signing in…" : "Sign in"}
          </button>
        </form>
        <p className="field-hint auth-bootstrap-note">
          On first launch, an administrator account must be provisioned through the backend environment settings.
        </p>
      </section>
    </main>
  );
}

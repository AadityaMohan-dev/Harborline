import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { api } from "./api";
import type { AppRole, AuthUser, CreateUserRequest, Transporter, UserAccount } from "./types";

const roles: { value: AppRole; label: string }[] = [
  { value: "ADMIN", label: "Admin" },
  { value: "DISPATCHER", label: "Dispatcher" },
  { value: "FLEET_MANAGER", label: "Fleet manager" },
  { value: "TRANSPORTER_OPERATOR", label: "Transporter operator" },
  { value: "CUSTOMER_READ_ONLY", label: "Customer read-only" },
];

export default function UserAdminScreen({
  currentUser,
  reloadVersion,
}: {
  currentUser: AuthUser;
  reloadVersion: number;
}) {
  const [users, setUsers] = useState<UserAccount[]>([]);
  const [transporters, setTransporters] = useState<Transporter[]>([]);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [role, setRole] = useState<AppRole>("DISPATCHER");
  const [transporterId, setTransporterId] = useState("");
  const [customerName, setCustomerName] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [internalReloadVersion, setInternalReloadVersion] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setLoadError(null);
    Promise.all([api.listUsers(controller.signal), api.getTransporters(controller.signal)])
      .then(([accounts, fleet]) => {
        setUsers(accounts);
        setTransporters(fleet);
        setTransporterId((current) => fleet.some((item) => item.id === current) ? current : fleet[0]?.id ?? "");
      })
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted) {
          setLoadError(requestError instanceof Error ? requestError.message : "Could not load user accounts.");
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [reloadVersion, internalReloadVersion]);

  async function createUser(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) return;
    setSaving(true);
    setActionError(null);
    setSuccess(null);
    const request: CreateUserRequest = {
      email: email.trim(),
      password,
      role,
      transporterId: role === "TRANSPORTER_OPERATOR" ? transporterId : null,
      customerName: role === "CUSTOMER_READ_ONLY" ? customerName.trim() : null,
    };
    try {
      const created = await api.createUser(request);
      setUsers((current) => [...current, created].sort((first, second) => first.email.localeCompare(second.email)));
      setEmail("");
      setPassword("");
      setCustomerName("");
      setSuccess(`Account created for ${created.email}.`);
    } catch (requestError) {
      setActionError(requestError instanceof Error ? requestError.message : "Could not create the account.");
    } finally {
      setSaving(false);
    }
  }

  async function disableUser(account: UserAccount) {
    if (!window.confirm(`Disable access for ${account.email}?`)) return;
    setActionError(null);
    setSuccess(null);
    try {
      await api.disableUser(account.id);
      setUsers((current) => current.map((item) => item.id === account.id ? { ...item, enabled: false } : item));
    } catch (requestError) {
      setActionError(requestError instanceof Error ? requestError.message : "Could not disable the account.");
    }
  }

  return (
    <div className="user-admin-screen">
      <section className="page-heading">
        <div>
          <p className="eyebrow">ACCESS CONTROL</p>
          <h1>User accounts</h1>
          <p className="page-subtitle">Create accounts with role-specific access and organization scope.</p>
        </div>
      </section>

      <section className="panel user-create-panel" aria-labelledby="create-user-title">
        <div className="panel-heading">
          <div><h2 id="create-user-title">Create account</h2><p>Passwords are stored as one-way hashes.</p></div>
        </div>
        <form className="user-create-form" onSubmit={(event) => void createUser(event)}>
          <label htmlFor="user-email">Email</label>
          <input id="user-email" type="email" autoComplete="off" value={email} onChange={(event) => setEmail(event.target.value)} required maxLength={254} />
          <label htmlFor="user-password">Temporary password</label>
          <input id="user-password" type="password" autoComplete="new-password" value={password} onChange={(event) => setPassword(event.target.value)} required minLength={12} maxLength={128} />
          <span className="field-hint">Use at least 12 characters. Share the temporary password securely.</span>
          <label htmlFor="user-role">Role</label>
          <select id="user-role" value={role} onChange={(event) => setRole(event.target.value as AppRole)}>
            {roles.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
          </select>
          {role === "TRANSPORTER_OPERATOR" && (
            <>
              <label htmlFor="user-transporter">Transporter scope</label>
              <select id="user-transporter" value={transporterId} onChange={(event) => setTransporterId(event.target.value)} required>
                <option value="">Select a transporter</option>
                {transporters.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
              </select>
            </>
          )}
          {role === "CUSTOMER_READ_ONLY" && (
            <>
              <label htmlFor="user-customer">Customer scope</label>
              <input id="user-customer" value={customerName} onChange={(event) => setCustomerName(event.target.value)} required maxLength={128} placeholder="Must match an existing shipment customer" />
            </>
          )}
          {actionError && <div className="notice notice-error" role="alert">{actionError}</div>}
          {success && <div className="notice notice-success" role="status">{success}</div>}
          <button className="button button-primary" type="submit" disabled={saving || loading}>
            {saving ? "Creating account…" : "Create account"}
          </button>
        </form>
      </section>

      <section className="panel user-list-panel" aria-labelledby="user-list-title">
        <div className="panel-heading">
          <div><h2 id="user-list-title">Accounts</h2><p>Disable access when an account should no longer sign in.</p></div>
          <button className="button button-secondary" type="button" onClick={() => setInternalReloadVersion((version) => version + 1)}>Refresh</button>
        </div>
        {loading ? <div className="small-empty" role="status">Loading accounts…</div> : loadError ? (
          <div className="notice notice-error" role="alert">{loadError}</div>
        ) : (
          <div className="user-list">
            {users.map((account) => (
              <article className="user-row" key={account.id}>
                <div>
                  <strong>{account.email}</strong>
                  <span>{roles.find((item) => item.value === account.role)?.label ?? account.role}
                    {account.transporterId ? ` · ${transporters.find((item) => item.id === account.transporterId)?.name ?? account.transporterId}` : ""}
                    {account.customerName ? ` · ${account.customerName}` : ""}
                  </span>
                </div>
                <div className="user-row-actions">
                  <span className={account.enabled ? "fleet-available" : "fleet-unavailable"}>{account.enabled ? "Active" : "Disabled"}</span>
                  {account.enabled && account.id !== currentUser.id && (
                    <button className="text-button" type="button" onClick={() => void disableUser(account)}>Disable</button>
                  )}
                  {account.id === currentUser.id && <span className="field-hint">You</span>}
                </div>
              </article>
            ))}
            {users.length === 0 && <div className="small-empty">No accounts have been configured.</div>}
          </div>
        )}
      </section>
    </div>
  );
}

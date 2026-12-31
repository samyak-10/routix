
const API_BASE_URL = "";

let accessToken = sessionStorage.getItem("accessToken");
let currentUser = null;
let organizations = [];
let managementUsers = [];
let allRoutes = [];
let auditRecords = [];
let selectedOrganizationId = null;

let editingRouteId = null;
let editingRouteOrgId = null;
let selectedRouteForHeaders = null;
let editingHeaderRuleId = null;

// =====================================================
// API COMMUNICATION
// =====================================================

async function apiRequest(endpoint, options = {}) {
    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
        ...options,
        headers: {
            "Content-Type": "application/json",
            ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
            ...options.headers
        }
    });

    if (response.status === 401) {
        logout();
        throw new Error("Your session has expired. Please sign in again.");
    }

    if (!response.ok) {
        const message = await response.text();
        throw new Error(message || `Request failed (${response.status})`);
    }

    if (response.status === 204) {
        return null;
    }

    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

function organizationRoutesUrl(orgId) {
    return `/api/organizations/${encodeURIComponent(orgId)}/routes`;
}

function routeUrl(orgId, routeId) {
    return `${organizationRoutesUrl(orgId)}/${encodeURIComponent(routeId)}`;
}

// =====================================================
// LOGIN
// =====================================================

const loginForm = document.getElementById("loginForm");
const loginButton = document.getElementById("loginButton");
const loginError = document.getElementById("loginError");

loginForm.addEventListener("submit", async event => {
    event.preventDefault();

    const username = document.getElementById("username").value.trim();
    const password = document.getElementById("password").value;

    loginError.textContent = "";
    loginButton.disabled = true;
    loginButton.textContent = "Signing in...";

    try {
        const response = await fetch("/api/auth/login", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ username, password })
        });

        if (!response.ok) {
            throw new Error("Invalid username or password.");
        }

        const data = await response.json();

        if (!data.accessToken) {
            throw new Error("Authentication token was not received.");
        }

        accessToken = data.accessToken;
        sessionStorage.setItem("accessToken", accessToken);

        await initializeDashboard();

    } catch (error) {
        loginError.textContent = error.message;
    } finally {
        loginButton.disabled = false;
        loginButton.textContent = "Sign In";
    }
});

// =====================================================
// JWT
// =====================================================

function decodeToken(token) {
    const payload = token.split(".")[1];
    const normalized = payload
        .replace(/-/g, "+")
        .replace(/_/g, "/");

    const padded = normalized.padEnd(
        normalized.length + (4 - normalized.length % 4) % 4,
        "="
    );

    return JSON.parse(atob(padded));
}

function isTokenValid(payload) {
    return Boolean(payload.exp && payload.exp * 1000 > Date.now());
}

// =====================================================
// DASHBOARD INITIALIZATION
// =====================================================

async function initializeDashboard() {
    try {
        const payload = decodeToken(accessToken);

        if (!isTokenValid(payload)) {
            logout();
            return;
        }

        currentUser = {
            username: payload.sub,
            role: payload.role,
            organizationId: payload.organizationId
        };

        selectedOrganizationId = currentUser.organizationId || null;

        document.getElementById("loginPage").classList.add("hidden");
        document.getElementById("dashboardPage").classList.remove("hidden");

        document.getElementById("loggedInUsername").textContent =
            currentUser.username || "User";

        document.getElementById("loggedInRole").textContent =
            currentUser.role || "Management User";

        // The route form is generated dynamically in routePanel.
        document.getElementById("routeFormContainer")?.classList.add("hidden");

        setupNavigation();
        await loadDashboardData();
        showSection("overview");

    } catch (error) {
        console.error("Dashboard initialization failed:", error);
        showDashboardError(error.message);
    }
}

// =====================================================
// LOAD DASHBOARD DATA
// =====================================================

async function loadDashboardData() {
    try {
        const isPlatformAdmin = currentUser.role === "PLATFORM_ADMIN";

        if (isPlatformAdmin) {
            const results = await Promise.all([
                apiRequest("/api/organizations"),
                apiRequest("/api/management-users")
            ]);

            organizations = results[0] || [];
            managementUsers = results[1] || [];
        }

        if (selectedOrganizationId) {
            const orgId = selectedOrganizationId;

            const results = await Promise.all([
                apiRequest(organizationRoutesUrl(orgId)),
                apiRequest(`/api/organizations/${orgId}/audit-logs`)
            ]);

            allRoutes = (results[0] || []).map(route => ({
                ...route,
                organizationId: route.organizationId ?? orgId
            }));

            auditRecords = results[1] || [];

        } else if (isPlatformAdmin) {
            const routeResults = await Promise.all(
                organizations.map(async org => {
                    const routes = await apiRequest(organizationRoutesUrl(org.id));

                    return (routes || []).map(route => ({
                        ...route,
                        organizationId: route.organizationId ?? org.id
                    }));
                })
            );

            allRoutes = routeResults.flat();

            const auditResults = await Promise.all(
                organizations.map(org =>
                    apiRequest(`/api/organizations/${org.id}/audit-logs`)
                )
            );

            auditRecords = auditResults.flat();

        } else {
            allRoutes = [];
            auditRecords = [];
        }

        renderDashboard();
        return true;

    } catch (error) {
        console.error("Dashboard loading failed:", error);
        showDashboardError(error.message);
        return false;
    }
}

// =====================================================
// DASHBOARD STATISTICS
// =====================================================

function renderDashboard() {
    const activeRoutes = allRoutes.filter(route => route.active).length;

    document.getElementById("organizationCount").textContent =
        currentUser.role === "PLATFORM_ADMIN"
            ? organizations.length
            : "1";

    document.getElementById("routeCount").textContent = allRoutes.length;

    document.getElementById("userCount").textContent =
        currentUser.role === "PLATFORM_ADMIN"
            ? managementUsers.length
            : "—";

    renderOrganizations();
    renderRoutes();
    renderUsers();
    renderAuditLogs();

    const statsGrid = document.querySelector("#overviewSection .stats-grid");

    if (statsGrid) {
        let activeCard = document.getElementById("activeRouteCard");

        if (!activeCard) {
            activeCard = document.createElement("div");
            activeCard.id = "activeRouteCard";
            activeCard.className = "stat-card";
            statsGrid.appendChild(activeCard);
        }

        activeCard.innerHTML = `
            <p>Active API Routes</p>
            <h3>${activeRoutes}</h3>
        `;
    }
}

// =====================================================
// ORGANIZATIONS
// =====================================================

function renderOrganizations() {
    const container = document.getElementById("organizationsContent");

    if (currentUser.role !== "PLATFORM_ADMIN") {
        container.innerHTML = "<p>Organization-wide administration is not available in this view.</p>";
        return;
    }

    if (!organizations.length) {
        container.innerHTML = "<p>No organizations found.</p>";
        return;
    }

    container.innerHTML = `
        <div class="table-wrapper">
            <table>
                <thead>
                    <tr>
                        <th>ID</th>
                        <th>Organization</th>
                        <th>Slug</th>
                        <th>Status</th>
                        <th>Created</th>
                    </tr>
                </thead>
                <tbody>
                    ${organizations.map(org => `
                        <tr>
                            <td>${escapeHTML(org.id)}</td>
                            <td>${escapeHTML(org.name)}</td>
                            <td>${escapeHTML(org.slug)}</td>
                            <td>
                                <span class="status ${org.status === "ACTIVE" ? "success" : "inactive"}">
                                    ${escapeHTML(org.status)}
                                </span>
                            </td>
                            <td>${formatDate(org.createdAt)}</td>
                        </tr>
                    `).join("")}
                </tbody>
            </table>
        </div>
    `;
}

// =====================================================
// API ROUTES - RENDER
// =====================================================

function renderRoutes() {
    const container = document.getElementById("routesContent");

    if (!allRoutes.length) {
        container.innerHTML = `
            <div class="stat-card">
                <p>No API routes found. Create your first route to get started.</p>
            </div>
        `;
        return;
    }

    container.innerHTML = `
        <div class="table-wrapper">
            <table>
                <thead>
                    <tr>
                        <th>Route Name</th>
                        <th>Route ID</th>
                        <th>Path</th>
                        <th>Target</th>
                        <th>Methods</th>
                        <th>Rate Limit</th>
                        <th>Timeout</th>
                        <th>Status</th>
                        <th>Version</th>
                        <th>Actions</th>
                    </tr>
                </thead>
                <tbody>
                    ${allRoutes.map((route, index) => `
                        <tr>
                            <td>${escapeHTML(route.name)}</td>
                            <td>${escapeHTML(route.routeId)}</td>
                            <td>${escapeHTML(route.pathPattern)}</td>
                            <td>${escapeHTML(route.targetBaseUrl)}</td>
                            <td>${escapeHTML((route.allowedMethods || []).join(", "))}</td>
                            <td>${escapeHTML(route.requestsPerMinute)} / min</td>
                            <td>${escapeHTML(route.responseTimeoutMs)} ms</td>
                            <td>
                                <span class="status ${route.active ? "success" : "inactive"}">
                                    ${route.active ? "ACTIVE" : "INACTIVE"}
                                </span>
                            </td>
                            <td>v${escapeHTML(route.configurationVersion)}</td>
                            <td>
                                <div class="route-actions">
                                    <button type="button" data-route-action="edit" data-index="${index}">Edit</button>
                                    <button type="button"
                                        data-route-action="status"
                                        data-index="${index}">
                                        ${route.active ? "Deactivate" : "Reactivate"}
                                    </button>
                                    <button type="button" data-route-action="headers" data-index="${index}">Headers</button>
                                    <button type="button" data-route-action="history" data-index="${index}">History</button>
                                </div>
                            </td>
                        </tr>
                    `).join("")}
                </tbody>
            </table>
        </div>
    `;
}

// =====================================================
// API ROUTES - CREATE / EDIT FORM
// =====================================================

function openRouteForm(orgId = null, routeId = null) {
    const panel = document.getElementById("routePanel");
    const isEdit = Boolean(routeId);

    editingRouteId = isEdit ? routeId : null;

    editingRouteOrgId = isEdit
        ? orgId
        : (selectedOrganizationId || organizations[0]?.id || "");

    const existing = isEdit
        ? allRoutes.find(route =>
            route.routeId === routeId &&
            String(route.organizationId) === String(orgId)
        )
        : null;

    if (isEdit && !existing) {
        panel.innerHTML = `
            <div class="stat-card">
                <p class="error-message">The selected route could not be found.</p>
            </div>
        `;
        return;
    }

    const isPlatformAdmin = currentUser.role === "PLATFORM_ADMIN";

    const organizationField = !isEdit && isPlatformAdmin
        ? `
            <label for="rfOrgId">Organization</label>
            <select id="rfOrgId" required>
                ${organizations.map(org => `
                    <option value="${escapeAttr(org.id)}"
                        ${String(org.id) === String(editingRouteOrgId) ? "selected" : ""}>
                        ${escapeHTML(org.name)} (#${escapeHTML(org.id)})
                    </option>
                `).join("")}
            </select>
        `
        : "";

    panel.innerHTML = `
        <div class="stat-card route-form-card">
            <h3>${isEdit ? "Edit API Route" : "Create API Route"}</h3>

            <form id="dynamicRouteForm" class="management-form">

                ${organizationField}

                <label for="rfName">Route Name</label>
                <input id="rfName" type="text" maxlength="150"
                    required value="${escapeAttr(existing?.name || "")}"
                    placeholder="e.g. Orders Service">

                ${!isEdit ? `
                    <label for="rfRouteId">Route ID</label>
                    <input id="rfRouteId" type="text" maxlength="100"
                        required placeholder="e.g. orders-api">
                ` : `
                    <label>Route ID</label>
                    <input type="text" value="${escapeAttr(routeId)}" disabled>
                `}

                <label for="rfPathPattern">Path Pattern</label>
                <input id="rfPathPattern" type="text" maxlength="500"
                    required value="${escapeAttr(existing?.pathPattern || "")}"
                    placeholder="/api/orders/**">

                <label for="rfTargetBaseUrl">Target Base URL</label>
                <input id="rfTargetBaseUrl" type="url" maxlength="500"
                    required value="${escapeAttr(existing?.targetBaseUrl || "")}"
                    placeholder="http://localhost:9000">

                <label for="rfTargetPathPrefix">Target Path Prefix</label>
                <input id="rfTargetPathPrefix" type="text" maxlength="500"
                    value="${escapeAttr(existing?.targetPathPrefix || "")}"
                    placeholder="/v1 (optional)">

                <label for="rfAllowedMethods">Allowed Methods</label>
                <input id="rfAllowedMethods" type="text"
                    required value="${escapeAttr((existing?.allowedMethods || ["GET"]).join(","))}"
                    placeholder="GET,POST,PUT,DELETE">
                <small>Separate HTTP methods with commas.</small>

                <div class="form-row">
                    <div>
                        <label for="rfRequestsPerMinute">Requests Per Minute</label>
                        <input id="rfRequestsPerMinute" type="number"
                            min="1" required
                            value="${escapeAttr(existing?.requestsPerMinute ?? 60)}">
                    </div>

                    <div>
                        <label for="rfResponseTimeoutMs">Response Timeout (ms)</label>
                        <input id="rfResponseTimeoutMs" type="number"
                            min="1" required
                            value="${escapeAttr(existing?.responseTimeoutMs ?? 5000)}">
                    </div>
                </div>

                <label class="checkbox-field" for="rfIdempotencyEnabled">
                    <input id="rfIdempotencyEnabled" type="checkbox"
                        ${existing?.idempotencyEnabled ? "checked" : ""}>
                    Enable Idempotency
                </label>

                <p id="routeFormError" class="error-message"></p>

                <div class="form-actions">
                    <button type="submit" id="routeSaveButton">
                        ${isEdit ? "Save Changes" : "Create Route"}
                    </button>
                    <button type="button" class="secondary-button"
                        onclick="closeRoutePanel()">Cancel</button>
                </div>
            </form>
        </div>
    `;

    document.getElementById("dynamicRouteForm")
        .addEventListener("submit", submitRouteForm);

    panel.scrollIntoView({ behavior: "smooth", block: "start" });
}

async function submitRouteForm(event) {
    event.preventDefault();

    const errorEl = document.getElementById("routeFormError");
    const saveButton = document.getElementById("routeSaveButton");

    errorEl.textContent = "";

    const orgId = editingRouteId
        ? editingRouteOrgId
        : (document.getElementById("rfOrgId")?.value || selectedOrganizationId);

    if (!orgId) {
        errorEl.textContent = "Please select an organization.";
        return;
    }

    const allowedMethods = document.getElementById("rfAllowedMethods")
        .value.split(",")
        .map(method => method.trim().toUpperCase())
        .filter(Boolean);

    if (!allowedMethods.length) {
        errorEl.textContent = "Enter at least one allowed HTTP method.";
        return;
    }

    const payload = {
        name: document.getElementById("rfName").value.trim(),
        pathPattern: document.getElementById("rfPathPattern").value.trim(),
        targetBaseUrl: document.getElementById("rfTargetBaseUrl").value.trim(),
        targetPathPrefix: document.getElementById("rfTargetPathPrefix").value.trim(),
        allowedMethods,
        requestsPerMinute: Number(document.getElementById("rfRequestsPerMinute").value),
        responseTimeoutMs: Number(document.getElementById("rfResponseTimeoutMs").value),
        idempotencyEnabled: document.getElementById("rfIdempotencyEnabled").checked
    };

    if (!payload.requestsPerMinute || payload.requestsPerMinute < 1 ||
        !payload.responseTimeoutMs || payload.responseTimeoutMs < 1) {
        errorEl.textContent = "Rate limit and timeout must be positive numbers.";
        return;
    }

    saveButton.disabled = true;
    saveButton.textContent = "Saving...";

    try {
        if (editingRouteId) {
            await apiRequest(routeUrl(orgId, editingRouteId), {
                method: "PUT",
                body: JSON.stringify(payload)
            });
        } else {
            payload.routeId = document.getElementById("rfRouteId").value.trim();

            await apiRequest(organizationRoutesUrl(orgId), {
                method: "POST",
                body: JSON.stringify(payload)
            });
        }

        closeRoutePanel();

        const loaded = await loadDashboardData();

        if (loaded) {
            showSection("routes");
            showNotice("routesContent",
                editingRouteId ? "Route updated successfully." : "Route created successfully.");
        }

    } catch (error) {
        errorEl.textContent = error.message;
        saveButton.disabled = false;
        saveButton.textContent = editingRouteId ? "Save Changes" : "Create Route";
    }
}

// =====================================================
// API ROUTES - ACTIVATE / DEACTIVATE
// =====================================================

async function toggleRouteStatus(orgId, routeId, active) {
    const action = active ? "reactivate" : "deactivate";

    if (!confirm(`Are you sure you want to ${action} route "${routeId}"?`)) {
        return;
    }

    try {
        await apiRequest(`${routeUrl(orgId, routeId)}/status`, {
            method: "PATCH",
            body: JSON.stringify({ active })
        });

        const loaded = await loadDashboardData();

        if (loaded) {
            showSection("routes");
            showNotice("routesContent",
                `Route ${active ? "reactivated" : "deactivated"} successfully.`);
        }

    } catch (error) {
        alert(`Failed to update route status: ${error.message}`);
    }
}

// =====================================================
// ROUTE PANEL CLOSE
// =====================================================

function closeRoutePanel() {
    editingRouteId = null;
    editingRouteOrgId = null;
    selectedRouteForHeaders = null;
    editingHeaderRuleId = null;

    const panel = document.getElementById("routePanel");

    if (panel) {
        panel.innerHTML = "";
    }
}

// =====================================================
// HEADER RULES - LOAD
// =====================================================

async function openHeaderRulesPanel(orgId, routeId) {
    selectedRouteForHeaders = { orgId, routeId };
    editingHeaderRuleId = null;

    const panel = document.getElementById("routePanel");

    panel.innerHTML = `
        <div class="stat-card">
            <p>Loading header rules for ${escapeHTML(routeId)}...</p>
        </div>
    `;

    try {
        const rules = await apiRequest(
            `${routeUrl(orgId, routeId)}/header-rules`
        );

        renderHeaderRulesPanel(rules || []);

    } catch (error) {
        panel.innerHTML = `
            <div class="stat-card">
                <p class="error-message">${escapeHTML(error.message)}</p>
                <button type="button" onclick="closeRoutePanel()">Close</button>
            </div>
        `;
    }
}

// =====================================================
// HEADER RULES - RENDER
// =====================================================

function renderHeaderRulesPanel(rules = []) {
    if (!selectedRouteForHeaders) return;

    const { orgId, routeId } = selectedRouteForHeaders;
    const panel = document.getElementById("routePanel");

    panel.innerHTML = `
        <div class="stat-card">
            <div class="panel-heading">
                <h3>Header Rules — ${escapeHTML(routeId)}</h3>
                <button type="button" class="secondary-button"
                    onclick="closeRoutePanel()">Close</button>
            </div>

            ${rules.length ? `
                <div class="table-wrapper">
                    <table>
                        <thead>
                            <tr>
                                <th>Direction</th>
                                <th>Action</th>
                                <th>Header Name</th>
                                <th>Header Value</th>
                                <th>Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${rules.map((rule, index) => `
                                <tr>
                                    <td>${escapeHTML(rule.direction)}</td>
                                    <td>${escapeHTML(rule.action)}</td>
                                    <td>${escapeHTML(rule.headerName)}</td>
                                    <td>${escapeHTML(rule.headerValue || "—")}</td>
                                    <td>
                                        <button type="button"
                                            data-header-action="edit"
                                            data-index="${index}">Edit</button>
                                        <button type="button"
                                            class="danger-button"
                                            data-header-action="delete"
                                            data-index="${index}">Delete</button>
                                    </td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>
            ` : `<p>No header rules configured for this route.</p>`}

            <form id="headerRuleForm" class="management-form header-form">
                <h4 id="hrFormTitle">Add Header Rule</h4>

                <label for="hrDirection">Direction</label>
                <input id="hrDirection" type="text" maxlength="20"
                    required placeholder="Enter direction">

                <label for="hrAction">Action</label>
                <input id="hrAction" type="text" maxlength="30"
                    required placeholder="Enter action">

                <label for="hrHeaderName">Header Name</label>
                <input id="hrHeaderName" type="text" maxlength="150"
                    required placeholder="X-Gateway-Source">

                <label for="hrHeaderValue">Header Value</label>
                <input id="hrHeaderValue" type="text" maxlength="1000"
                    placeholder="routix">

                <p id="hrFormError" class="error-message"></p>

                <div class="form-actions">
                    <button type="submit" id="headerRuleSaveButton">Save Rule</button>
                    <button type="button" class="secondary-button"
                        onclick="resetHeaderRuleForm()">Reset</button>
                </div>
            </form>
        </div>
    `;

    document.getElementById("headerRuleForm")
        .addEventListener("submit", submitHeaderRuleForm);

    panel.scrollIntoView({ behavior: "smooth", block: "start" });
}

// =====================================================
// HEADER RULES - EDIT
// =====================================================

function populateHeaderRuleForm(rule) {
    editingHeaderRuleId = rule.id;

    document.getElementById("hrFormTitle").textContent =
        `Edit Header Rule #${rule.id}`;

    document.getElementById("hrDirection").value = rule.direction || "";
    document.getElementById("hrAction").value = rule.action || "";
    document.getElementById("hrHeaderName").value = rule.headerName || "";
    document.getElementById("hrHeaderValue").value = rule.headerValue || "";

    document.getElementById("headerRuleSaveButton").textContent = "Update Rule";
    document.getElementById("hrFormError").textContent = "";
}

function resetHeaderRuleForm() {
    editingHeaderRuleId = null;

    const form = document.getElementById("headerRuleForm");

    if (form) {
        form.reset();
    }

    document.getElementById("hrFormTitle").textContent = "Add Header Rule";
    document.getElementById("headerRuleSaveButton").textContent = "Save Rule";
    document.getElementById("hrFormError").textContent = "";
}

// =====================================================
// HEADER RULES - CREATE / UPDATE
// =====================================================

async function submitHeaderRuleForm(event) {
    event.preventDefault();

    if (!selectedRouteForHeaders) return;

    const { orgId, routeId } = selectedRouteForHeaders;
    const errorEl = document.getElementById("hrFormError");
    const saveButton = document.getElementById("headerRuleSaveButton");

    errorEl.textContent = "";

    const payload = {
        direction: document.getElementById("hrDirection").value.trim(),
        action: document.getElementById("hrAction").value.trim(),
        headerName: document.getElementById("hrHeaderName").value.trim(),
        headerValue: document.getElementById("hrHeaderValue").value
    };

    saveButton.disabled = true;
    saveButton.textContent = "Saving...";

    try {
        const base = `${routeUrl(orgId, routeId)}/header-rules`;

        if (editingHeaderRuleId) {
            await apiRequest(`${base}/${editingHeaderRuleId}`, {
                method: "PUT",
                body: JSON.stringify(payload)
            });
        } else {
            await apiRequest(base, {
                method: "POST",
                body: JSON.stringify(payload)
            });
        }

        await openHeaderRulesPanel(orgId, routeId);

        // Refresh route versions and dashboard statistics.
        await loadDashboardData();

    } catch (error) {
        errorEl.textContent = error.message;
        saveButton.disabled = false;
        saveButton.textContent = editingHeaderRuleId ? "Update Rule" : "Save Rule";
    }
}

// =====================================================
// HEADER RULES - DELETE
// =====================================================

async function deleteHeaderRule(orgId, routeId, ruleId) {
    if (!confirm(`Delete header rule #${ruleId}? This cannot be undone.`)) {
        return;
    }

    try {
        await apiRequest(
            `${routeUrl(orgId, routeId)}/header-rules/${ruleId}`,
            { method: "DELETE" }
        );

        await openHeaderRulesPanel(orgId, routeId);
        await loadDashboardData();

    } catch (error) {
        alert(`Failed to delete header rule: ${error.message}`);
    }
}

// =====================================================
// ROUTE HISTORY
// =====================================================

async function openRouteHistoryPanel(orgId, routeId) {
    const panel = document.getElementById("routePanel");

    panel.innerHTML = `
        <div class="stat-card">
            <p>Loading history for ${escapeHTML(routeId)}...</p>
        </div>
    `;

    try {
        const history = await apiRequest(
            `${routeUrl(orgId, routeId)}/history`
        );

        renderRouteHistoryPanel(history || [], routeId);

    } catch (error) {
        panel.innerHTML = `
            <div class="stat-card">
                <p class="error-message">${escapeHTML(error.message)}</p>
                <button type="button" onclick="closeRoutePanel()">Close</button>
            </div>
        `;
    }
}

function renderRouteHistoryPanel(history, routeId) {
    const panel = document.getElementById("routePanel");

    panel.innerHTML = `
        <div class="stat-card">
            <div class="panel-heading">
                <h3>Route History — ${escapeHTML(routeId)}</h3>
                <button type="button" class="secondary-button"
                    onclick="closeRoutePanel()">Close</button>
            </div>

            ${history.length ? `
                <div class="table-wrapper">
                    <table>
                        <thead>
                            <tr>
                                <th>Version</th>
                                <th>Change Type</th>
                                <th>Created At</th>
                                <th>Configuration</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${history.map((item, index) => `
                                <tr>
                                    <td>v${escapeHTML(item.versionNumber ?? item.configurationVersion ?? item.version ?? "—")}</td>
                                    <td>${escapeHTML(item.changeType ?? item.action ?? "—")}</td>
                                    <td>${formatDate(item.createdAt ?? item.changedAt)}</td>
                                    <td>
                                        <button type="button"
                                            data-history-index="${index}">
                                            View Snapshot
                                        </button>
                                    </td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>

                <div id="historySnapshot" class="snapshot-view hidden"></div>
            ` : `<p>No history records found for this route.</p>`}
        </div>
    `;

    // Store history for the snapshot buttons.
    panel._routeHistory = history;
    panel.scrollIntoView({ behavior: "smooth", block: "start" });
}

function showHistorySnapshot(index) {
    const panel = document.getElementById("routePanel");
    const history = panel._routeHistory || [];
    const item = history[index];

    if (!item) return;

    let snapshot = item.configurationSnapshot;

    if (typeof snapshot === "string") {
        try {
            snapshot = JSON.parse(snapshot);
        } catch {
            // Keep it as plain text if it is not valid JSON.
        }
    }

    const snapshotElement = document.getElementById("historySnapshot");

    snapshotElement.classList.remove("hidden");
    snapshotElement.innerHTML = `
        <h4>Configuration Snapshot — Version ${escapeHTML(item.versionNumber ?? "—")}</h4>
        <pre>${escapeHTML(
        typeof snapshot === "object"
            ? JSON.stringify(snapshot, null, 2)
            : snapshot ?? "No snapshot available."
    )}</pre>
    `;
}

// =====================================================
// ROUTE ACTION EVENT HANDLING
// =====================================================

document.getElementById("routesContent").addEventListener("click", event => {
    const button = event.target.closest("[data-route-action]");

    if (!button) return;

    const route = allRoutes[Number(button.dataset.index)];

    if (!route) return;

    switch (button.dataset.routeAction) {
        case "edit":
            openRouteForm(route.organizationId, route.routeId);
            break;

        case "status":
            toggleRouteStatus(
                route.organizationId,
                route.routeId,
                !route.active
            );
            break;

        case "headers":
            openHeaderRulesPanel(route.organizationId, route.routeId);
            break;

        case "history":
            openRouteHistoryPanel(route.organizationId, route.routeId);
            break;
    }
});

document.getElementById("routePanel").addEventListener("click", event => {
    const headerButton = event.target.closest("[data-header-action]");

    if (headerButton) {
        const rules = window.currentHeaderRules || [];
        const rule = rules[Number(headerButton.dataset.index)];

        if (!rule || !selectedRouteForHeaders) return;

        if (headerButton.dataset.headerAction === "edit") {
            populateHeaderRuleForm(rule);
        } else if (headerButton.dataset.headerAction === "delete") {
            deleteHeaderRule(
                selectedRouteForHeaders.orgId,
                selectedRouteForHeaders.routeId,
                rule.id
            );
        }

        return;
    }

    const historyButton = event.target.closest("[data-history-index]");

    if (historyButton) {
        showHistorySnapshot(Number(historyButton.dataset.historyIndex));
    }
});

// Keep the latest header rules available for edit/delete buttons.
const originalRenderHeaderRulesPanel = renderHeaderRulesPanel;

renderHeaderRulesPanel = function (rules = []) {
    window.currentHeaderRules = rules;
    originalRenderHeaderRulesPanel(rules);
};

// =====================================================
// MANAGEMENT USERS
// =====================================================

function renderUsers() {
    const container = document.getElementById("usersContent");

    if (currentUser.role !== "PLATFORM_ADMIN") {
        container.innerHTML = "<p>User management is not available in this view.</p>";
        return;
    }

    if (!managementUsers.length) {
        container.innerHTML = "<p>No management users found.</p>";
        return;
    }

    container.innerHTML = `
        <div class="table-wrapper">
            <table>
                <thead>
                    <tr>
                        <th>ID</th>
                        <th>Username</th>
                        <th>Role</th>
                        <th>Organization ID</th>
                        <th>Status</th>
                        <th>Created</th>
                    </tr>
                </thead>
                <tbody>
                    ${managementUsers.map(user => `
                        <tr>
                            <td>${escapeHTML(user.id)}</td>
                            <td>${escapeHTML(user.username)}</td>
                            <td>${escapeHTML(user.role)}</td>
                            <td>${user.organizationId ?? "Platform"}</td>
                            <td>
                                <span class="status ${user.enabled ? "success" : "inactive"}">
                                    ${user.enabled ? "ENABLED" : "DISABLED"}
                                </span>
                            </td>
                            <td>${formatDate(user.createdAt)}</td>
                        </tr>
                    `).join("")}
                </tbody>
            </table>
        </div>
    `;
}

// =====================================================
// AUDIT LOGS
// =====================================================

function renderAuditLogs() {
    const container = document.getElementById("auditContent");

    if (!auditRecords.length) {
        container.innerHTML = "<p>No audit records found.</p>";
        return;
    }

    const sortedRecords = [...auditRecords].sort((a, b) =>
        new Date(b.createdAt) - new Date(a.createdAt)
    );

    container.innerHTML = `
        <div class="table-wrapper">
            <table>
                <thead>
                    <tr>
                        <th>Actor</th>
                        <th>Action</th>
                        <th>Resource</th>
                        <th>Resource ID</th>
                        <th>Result</th>
                        <th>Duration</th>
                        <th>Time</th>
                    </tr>
                </thead>
                <tbody>
                    ${sortedRecords.map(record => `
                        <tr>
                            <td>${escapeHTML(record.actor)}</td>
                            <td>${escapeHTML(record.action)}</td>
                            <td>${escapeHTML(record.resourceType)}</td>
                            <td>${escapeHTML(record.resourceId)}</td>
                            <td>${escapeHTML(record.result)}</td>
                            <td>${record.durationMs ?? "—"} ms</td>
                            <td>${formatDate(record.createdAt)}</td>
                        </tr>
                    `).join("")}
                </tbody>
            </table>
        </div>
    `;
}

// =====================================================
// NAVIGATION
// =====================================================

function setupNavigation() {
    document.querySelectorAll(".nav-link").forEach(link => {
        link.addEventListener("click", event => {
            event.preventDefault();

            document.querySelectorAll(".nav-link").forEach(item =>
                item.classList.remove("active")
            );

            link.classList.add("active");
            showSection(link.dataset.section);
        });
    });
}

function showSection(sectionName) {
    document.querySelectorAll(".content-section").forEach(section =>
        section.classList.add("hidden")
    );

    const selected = document.getElementById(`${sectionName}Section`);

    if (selected) {
        selected.classList.remove("hidden");
    }

    const titles = {
        overview: "Overview",
        organizations: "Organizations",
        routes: "API Routes",
        users: "Management Users",
        audit: "Audit Logs"
    };

    document.getElementById("pageTitle").textContent =
        titles[sectionName] || "Dashboard";

    document.querySelectorAll(".nav-link").forEach(link => {
        link.classList.toggle("active", link.dataset.section === sectionName);
    });
}

// =====================================================
// UI HELPERS
// =====================================================

function showNotice(containerId, message) {
    const container = document.getElementById(containerId);

    if (!container) return;

    const notice = document.createElement("p");
    notice.className = "success-message";
    notice.textContent = message;

    container.prepend(notice);

    setTimeout(() => notice.remove(), 5000);
}

function escapeHTML(value) {
    return String(value ?? "—").replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[char]);
}

function escapeAttr(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");
}

function formatDate(value) {
    if (!value) return "—";

    const date = new Date(value);

    return Number.isNaN(date.getTime())
        ? "—"
        : date.toLocaleString();
}

function showDashboardError(message) {
    const overview = document.getElementById("overviewSection");

    let errorBox = document.getElementById("dashboardError");

    if (!errorBox) {
        errorBox = document.createElement("div");
        errorBox.id = "dashboardError";
        errorBox.className = "error-message";
        overview.prepend(errorBox);
    }

    errorBox.innerHTML = `
        <p>${escapeHTML(message)}</p>
        <button type="button" onclick="loadDashboardData()">Retry</button>
    `;
}

// =====================================================
// LOGOUT
// =====================================================

function logout() {
    sessionStorage.removeItem("accessToken");

    accessToken = null;
    currentUser = null;
    organizations = [];
    managementUsers = [];
    allRoutes = [];
    auditRecords = [];
    selectedOrganizationId = null;

    document.getElementById("dashboardPage").classList.add("hidden");
    document.getElementById("loginPage").classList.remove("hidden");

    loginForm.reset();
    loginError.textContent = "";
}

document.getElementById("logoutButton").addEventListener("click", logout);

// =====================================================
// RESTORE SESSION
// =====================================================

if (accessToken) {
    try {
        const payload = decodeToken(accessToken);

        if (isTokenValid(payload)) {
            initializeDashboard();
        } else {
            logout();
        }
    } catch (error) {
        logout();
    }
}

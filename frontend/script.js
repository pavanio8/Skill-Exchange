const API_BASE_URL = window.SKILLSWAP_API_URL || "http://localhost:8080";
let currentUserId = null;
let currentProfile = null;
let activeReviewUserId = null;

function getToken() {
    return localStorage.getItem("token");
}

function renderOwnAvatar(user) {
    const avatar = document.getElementById("profileInitial");
    if (!avatar) return;
    if (user.profileImageUrl?.startsWith("/uploads/avatars/")) {
        const image = createElement("img", "", "");
        image.src = new URL(user.profileImageUrl, API_BASE_URL).href;
        image.alt = "";
        avatar.replaceChildren(image);
    } else {
        avatar.textContent = (user.name || "S").trim().charAt(0).toUpperCase();
    }
    const preview = document.getElementById("avatarPreview");
    if (preview) {
        preview.hidden = !user.profileImageUrl?.startsWith("/uploads/avatars/");
        if (!preview.hidden) preview.src = new URL(user.profileImageUrl, API_BASE_URL).href;
        else preview.removeAttribute("src");
    }
}

async function apiRequest(endpoint, options = {}) {
    if (window.location.protocol === "file:") {
        throw new Error("Open SkillSwap through Live Server at http://localhost:5500, not as a file. Browsers block API access from file:// pages.");
    }
    const headers = { ...options.headers };
    if (options.body !== undefined && !(options.body instanceof FormData)) headers["Content-Type"] = "application/json";
    if (getToken()) headers.Authorization = `Bearer ${getToken()}`;

    const controller = new AbortController();
    const timeoutId = window.setTimeout(() => controller.abort(), 12000);
    let response;
    try {
        response = await fetch(`${API_BASE_URL}${endpoint}`, {
            ...options,
            headers,
            signal: controller.signal
        });
    } catch (error) {
        if (error.name === "AbortError") {
            throw new Error(`SkillSwap did not respond within 12 seconds for ${endpoint}. Check the backend and database.`);
        }
        throw new Error(`Could not reach SkillSwap at ${API_BASE_URL}. Check that the backend is running and CORS is configured.`);
    } finally {
        window.clearTimeout(timeoutId);
    }

    const text = await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }
    if (!response.ok) {
        const message = data && typeof data === "object"
            ? data.message || data.error || data.detail
            : data;
        throw new Error(message || `Request failed (${response.status}).`);
    }
    return data;
}

function setMessage(elementId, message, kind = "error") {
    const element = document.getElementById(elementId);
    if (!element) return;
    element.textContent = message;
    element.classList.toggle("message-error", kind === "error");
    element.classList.toggle("message-success", kind === "success");
}

function createElement(tag, className, text) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (text !== undefined) element.textContent = text;
    return element;
}

function createMemberAvatar(user, className = "") {
    const avatar = createElement("span", `member-avatar ${className}`.trim());
    if (user.profileImageUrl?.startsWith("/uploads/avatars/")) {
        const image = createElement("img");
        image.src = new URL(user.profileImageUrl, API_BASE_URL).href;
        image.alt = "";
        avatar.appendChild(image);
    } else {
        avatar.textContent = (user.name || "M").trim().charAt(0).toUpperCase();
    }
    return avatar;
}

function getArray(result, key) {
    if (Array.isArray(result)) return result;
    if (Array.isArray(result?.[key])) return result[key];
    if (Array.isArray(result?.content)) return result.content;
    throw new Error("The server returned an unexpected list response.");
}

document.querySelectorAll("[data-toggle-password]").forEach((button) => {
    button.addEventListener("click", () => {
        const input = document.getElementById(button.dataset.togglePassword);
        if (!input) return;
        const shouldShow = input.type === "password";
        input.type = shouldShow ? "text" : "password";
        button.textContent = shouldShow ? "Hide" : "Show";
        button.setAttribute("aria-label", `${shouldShow ? "Hide" : "Show"} password`);
    });
});

const loginForm = document.getElementById("loginForm");
const adminLoginMode = new URLSearchParams(window.location.search).get("admin") === "1";
if (loginForm && adminLoginMode) {
    document.title = "Admin sign in — SkillSwap";
    document.getElementById("loginEyebrow").textContent = "Administrator access";
    document.getElementById("loginHeading").textContent = "Welcome to your admin workspace.";
    document.getElementById("loginIntro").textContent = "Sign in with the first administrator account.";
    loginForm.querySelector('button[type="submit"]').firstChild.textContent = "Admin sign in ";
}
if (loginForm) {
    loginForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const submitButton = loginForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("loginMessage", "");
        try {
            const data = await apiRequest("/api/auth/login", {
                method: "POST",
                body: JSON.stringify({
                    email: document.getElementById("loginEmail").value.trim(),
                    password: document.getElementById("loginPassword").value
                })
            });
            if (!data?.token) throw new Error("The server did not return an authentication token.");
            localStorage.setItem("token", data.token);
            if (adminLoginMode) {
                const user = await apiRequest("/api/users/me");
                if (user.role !== "ADMIN") {
                    localStorage.removeItem("token");
                    throw new Error("This account does not have administrator access.");
                }
            }
            window.location.href = "dashboard.html";
        } catch (error) {
            setMessage("loginMessage", error.message);
        } finally {
            submitButton.disabled = false;
        }
    });
}

const authQuery = new URLSearchParams(window.location.search);
const forgotPasswordPanel = document.getElementById("forgotPasswordPanel");
const resetPasswordPanel = document.getElementById("resetPasswordPanel");
if (loginForm && authQuery.get("forgot") === "1") {
    loginForm.hidden = true;
    forgotPasswordPanel.hidden = false;
    document.getElementById("loginHeading").textContent = "Let’s get you back in.";
}
if (loginForm && authQuery.has("reset")) {
    loginForm.hidden = true;
    forgotPasswordPanel.hidden = true;
    resetPasswordPanel.hidden = false;
    document.getElementById("loginHeading").textContent = "Choose a new password.";
}

const forgotPasswordForm = document.getElementById("forgotPasswordForm");
if (forgotPasswordForm) {
    forgotPasswordForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const button = forgotPasswordForm.querySelector('button[type="submit"]');
        button.disabled = true;
        setMessage("forgotPasswordMessage", "");
        try {
            const result = await apiRequest("/api/auth/forgot-password", {
                method: "POST",
                body: JSON.stringify({ email: document.getElementById("forgotEmail").value.trim() })
            });
            setMessage("forgotPasswordMessage", result.message || "If the address is registered, a reset link will be sent.", "success");
        } catch (error) {
            setMessage("forgotPasswordMessage", error.message);
        } finally {
            button.disabled = false;
        }
    });
}

const resetPasswordForm = document.getElementById("resetPasswordForm");
if (resetPasswordForm) {
    resetPasswordForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const password = document.getElementById("resetNewPassword").value;
        if (password !== document.getElementById("resetConfirmPassword").value) {
            setMessage("resetPasswordMessage", "The passwords do not match.");
            return;
        }
        const token = authQuery.get("reset");
        if (!token) {
            setMessage("resetPasswordMessage", "The reset link is missing its one-time token.");
            return;
        }
        const button = resetPasswordForm.querySelector('button[type="submit"]');
        button.disabled = true;
        setMessage("resetPasswordMessage", "");
        try {
            const result = await apiRequest("/api/auth/reset-password", {
                method: "POST",
                body: JSON.stringify({ token, newPassword: password })
            });
            setMessage("resetPasswordMessage", result.message || "Password reset successful.", "success");
            resetPasswordForm.reset();
            window.setTimeout(() => { window.location.replace("login.html"); }, 1500);
        } catch (error) {
            setMessage("resetPasswordMessage", error.message);
        } finally {
            button.disabled = false;
        }
    });
}

const registerForm = document.getElementById("registerForm");
const adminRegistrationMode = new URLSearchParams(window.location.search).get("admin") === "1";
const memberRegistration = document.getElementById("memberRegistration");
const adminRegistration = document.getElementById("adminRegistration");
if (memberRegistration && adminRegistration) {
    memberRegistration.hidden = adminRegistrationMode;
    adminRegistration.hidden = !adminRegistrationMode;
    if (adminRegistrationMode) {
        document.title = "Admin sign up — SkillSwap";
        document.getElementById("registerEyebrow").textContent = "Protected administrator setup";
        document.getElementById("registerHeading").textContent = "Create the first admin account.";
        document.getElementById("registerIntro").textContent = "Use the one-time setup key configured when the local backend starts.";
    }
}
if (registerForm) {
    registerForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const password = document.getElementById("registerPassword").value;
        if (password !== document.getElementById("registerConfirmPassword").value) {
            setMessage("registerMessage", "Those passwords don’t match. Please try again.");
            return;
        }
        const submitButton = registerForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("registerMessage", "");
        try {
            await apiRequest("/api/auth/register", {
                method: "POST",
                body: JSON.stringify({
                    name: document.getElementById("registerName").value.trim(),
                    email: document.getElementById("registerEmail").value.trim(),
                    password,
                    role: document.getElementById("registerRole").value,
                    skillsToLearn: document.getElementById("skillsToLearn").value.trim(),
                    skillsToTeach: document.getElementById("skillsToTeach").value.trim()
                })
            });
            setMessage("registerMessage", "Your account is ready. Taking you to log in…", "success");
            registerForm.reset();
            window.setTimeout(() => { window.location.href = "login.html"; }, 1200);
        } catch (error) {
            setMessage("registerMessage", error.message);
        } finally {
            submitButton.disabled = false;
        }
    });
}

const adminRegisterForm = document.getElementById("adminRegisterForm");
if (adminRegisterForm) {
    adminRegisterForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const password = document.getElementById("adminRegisterPassword").value;
        if (password !== document.getElementById("adminRegisterConfirmPassword").value) {
            setMessage("adminRegisterMessage", "Those passwords don’t match. Please try again.");
            return;
        }
        const submitButton = adminRegisterForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("adminRegisterMessage", "");
        try {
            await apiRequest("/api/auth/admin/register", {
                method: "POST",
                body: JSON.stringify({
                    name: document.getElementById("adminRegisterName").value.trim(),
                    email: document.getElementById("adminRegisterEmail").value.trim(),
                    password,
                    setupKey: document.getElementById("adminSetupKey").value
                })
            });
            adminRegisterForm.reset();
            setMessage("adminRegisterMessage", "Admin account created. Redirecting to admin sign in…", "success");
            window.setTimeout(() => { window.location.href = "login.html?admin=1"; }, 1200);
        } catch (error) {
            setMessage("adminRegisterMessage", error.message);
        } finally {
            submitButton.disabled = false;
        }
    });
}

const logoutButton = document.getElementById("logoutBtn");
if (logoutButton) {
    if (!getToken()) {
        window.location.replace("login.html");
    } else {
        loadDashboard();
    }
    logoutButton.addEventListener("click", () => {
        localStorage.removeItem("token");
        window.location.href = "login.html";
    });
}

const sidebarLinks = [...document.querySelectorAll(".sidebar-link[href^='#']")];
function updateSidebarNavigation() {
    const defaultHash = document.getElementById("adminPanel")?.hidden === false ? "#adminPanel" : "#explore";
    const activeHash = sidebarLinks.some((link) => link.getAttribute("href") === window.location.hash && !link.hidden)
        ? window.location.hash
        : defaultHash;
    sidebarLinks.forEach((link) => {
        const isActive = link.getAttribute("href") === activeHash;
        link.classList.toggle("is-active", isActive);
        if (isActive) link.setAttribute("aria-current", "location");
        else link.removeAttribute("aria-current");
    });
}
if (sidebarLinks.length) {
    updateSidebarNavigation();
    window.addEventListener("hashchange", updateSidebarNavigation);
}

async function loadDashboard() {
    const user = await loadProfile();
    const connectionHint = document.getElementById("dashboardConnectionHint");
    if (connectionHint) connectionHint.hidden = Boolean(user);
    const isAdmin = user?.role === "ADMIN";
    document.getElementById("adminPanel").hidden = !isAdmin;
    document.querySelectorAll("[data-admin-navigation]").forEach((link) => { link.hidden = !isAdmin; });
    document.querySelectorAll("[data-member-navigation], [data-member-only]").forEach((element) => { element.hidden = isAdmin; });
    if (isAdmin) {
        document.getElementById("dashboardEyebrow").textContent = "Administrator workspace";
        document.getElementById("dashboardIntro").textContent = "Review live platform totals and keep SkillSwap running smoothly.";
        updateSidebarNavigation();
        await loadAdminOverview();
        return;
    }
    await Promise.all([loadMySkills(), loadSkills(), loadPeople(""), loadRequests(), loadConversations(), loadNotifications()]);
}

async function loadProfile() {
    const profileElement = document.getElementById("profileDetails");
    if (!profileElement) return null;
    try {
        const user = await apiRequest("/api/users/me");
        currentProfile = user;
        currentUserId = Number(user.id);
        document.getElementById("welcomeName").textContent = user.name || "friend";
        renderOwnAvatar(user);
        document.getElementById("profileName").value = user.name || "";
        document.getElementById("profileBio").value = user.bio || "";
        document.getElementById("profileLocation").value = user.location || "";
        renderOwnAvatar(user);
        renderProfileDetails(profileElement, user);
        return user;
    } catch (error) {
        profileElement.textContent = `Unable to load your profile: ${error.message}`;
        return null;
    }
}

async function loadAdminOverview() {
    const container = document.getElementById("adminStats");
    try {
        const stats = await apiRequest("/api/admin/overview");
        const labels = [
            ["Members", stats.members],
            ["Skill listings", stats.skills],
            ["Exchange requests", stats.requests],
            ["Messages", stats.messages]
        ];
        if (labels.some(([, value]) => !Number.isFinite(Number(value)))) {
            throw new Error("The server returned incomplete admin totals.");
        }
        container.replaceChildren(...labels.map(([label, value]) => {
            const card = createElement("article", "admin-stat-card");
            card.append(createElement("span", "", label), createElement("strong", "", String(value)));
            return card;
        }));
    } catch (error) {
        renderEmpty(container, `Unable to load admin overview: ${error.message}`);
    }
}

function renderProfileDetails(profileElement, user) {
    profileElement.replaceChildren();
    if (user.demo) {
        profileElement.appendChild(createElement("p", "demo-label", `DEMO SAMPLE · ${user.demoCode || "DEMO ACCOUNT"}`));
    }
    const details = [
        ["Email", user.email],
        ["I’m here to", user.role],
        ["Skills I can share", user.skillsToTeach],
        ["Skills I want to learn", user.skillsToLearn],
        ["About me", user.bio],
        ["Location", user.location]
    ];
    details.forEach(([label, value]) => {
        if (!value) return;
        const row = createElement("p", "profile-row");
        row.append(createElement("strong", "", `${label}: `), document.createTextNode(value));
        profileElement.appendChild(row);
    });
    if (!profileElement.childElementCount) profileElement.textContent = "Add skills to your profile to help others find a great match.";
}

const profileEditForm = document.getElementById("profileEditForm");
if (profileEditForm) {
    document.getElementById("editProfileBtn").addEventListener("click", () => {
        profileEditForm.hidden = false;
        document.getElementById("profileName").focus();
    });
    document.getElementById("cancelProfileEdit").addEventListener("click", () => {
        if (currentProfile) {
            document.getElementById("profileName").value = currentProfile.name || "";
            document.getElementById("profileBio").value = currentProfile.bio || "";
            document.getElementById("profileLocation").value = currentProfile.location || "";
        }
        profileEditForm.hidden = true;
        setMessage("profileMessage", "");
    });
    profileEditForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const submitButton = profileEditForm.querySelector('button[type="submit"]');
        const name = document.getElementById("profileName").value.trim();
        if (!name) {
            setMessage("profileMessage", "Your name is required.");
            return;
        }
        submitButton.disabled = true;
        setMessage("profileMessage", "");
        try {
            const user = await apiRequest("/api/users/me", {
                method: "PUT",
                body: JSON.stringify({
                    name,
                    bio: document.getElementById("profileBio").value.trim(),
                    location: document.getElementById("profileLocation").value.trim()
                })
            });
            currentProfile = user;
            document.getElementById("welcomeName").textContent = user.name || "friend";
            document.getElementById("profileInitial").textContent = (user.name || "S").trim().charAt(0).toUpperCase();
            renderProfileDetails(document.getElementById("profileDetails"), user);
            profileEditForm.hidden = true;
            setMessage("profileMessage", "Your profile was updated.", "success");
        } catch (error) {
            setMessage("profileMessage", `Unable to update your profile: ${error.message}`);
        } finally {
            submitButton.disabled = false;
        }
    });
}

const skillForm = document.getElementById("skillForm");
if (skillForm) {
    skillForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const submitButton = skillForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("skillMessage", "");
        try {
            await apiRequest("/api/skills", {
                method: "POST",
                body: JSON.stringify({
                    name: document.getElementById("skillName").value.trim(),
                    description: document.getElementById("skillDescription").value.trim(),
                    type: document.getElementById("skillType").value,
                    category: document.getElementById("skillCategory").value.trim(),
                    level: document.getElementById("skillLevel").value
                })
            });
            setMessage("skillMessage", "Skill added to your profile.", "success");
            skillForm.reset();
            await Promise.all([loadMySkills(), loadSkills()]);
        } catch (error) {
            setMessage("skillMessage", error.message);
        } finally {
            submitButton.disabled = false;
        }
    });
}

function renderEmpty(container, message) {
    container.replaceChildren(createElement("p", "empty-state", message));
}

function renderSkillsByCategory(container, skills) {
    const categoryNavigation = document.getElementById("skillCategoryNav");
    const categories = new Map();
    skills.forEach((skill) => {
        const label = skill.category?.trim() || "Other";
        const key = label.toLocaleLowerCase();
        if (!categories.has(key)) categories.set(key, { label, skills: [] });
        categories.get(key).skills.push(skill);
    });
    const groups = [...categories.values()].sort((first, second) => first.label.localeCompare(second.label));
    categoryNavigation.replaceChildren(...groups.map((group, index) => {
        const link = createElement("a", "category-link", group.label);
        link.href = `#skill-category-${index}`;
        return link;
    }));
    container.replaceChildren(...groups.map((group, index) => {
        const section = createElement("section", "skill-category-group");
        section.id = `skill-category-${index}`;
        section.appendChild(createElement("h3", "", group.label));
        const cards = createElement("div", "category-skill-grid");
        cards.replaceChildren(...group.skills.map((skill) => createSkillCard(skill)));
        section.appendChild(cards);
        return section;
    }));
}

async function loadMySkills() {
    const container = document.getElementById("mySkillsList");
    if (!container) return;
    try {
        const skills = getArray(await apiRequest("/api/skills/mine"), "skills");
        if (!skills.length) return renderEmpty(container, "Your skill list is empty for now. Add a skill above to get started.");
        container.replaceChildren(...skills.map((skill) => createSkillCard(skill, { owned: true })));
    } catch (error) {
        renderEmpty(container, `Unable to load your skills: ${error.message}`);
    }
}

async function loadSkills() {
    const container = document.getElementById("skillsList");
    if (!container) return;
    const categoryNavigation = document.getElementById("skillCategoryNav");
    const query = new URLSearchParams({ type: document.getElementById("skillTypeFilter")?.value || "TEACH" });
    const search = document.getElementById("skillSearch")?.value.trim();
    const category = document.getElementById("categoryFilter")?.value.trim();
    if (search) query.set("search", search);
    if (category) query.set("category", category);
    container.replaceChildren(createElement("p", "empty-state", "Finding skills…"));
    try {
        const skills = getArray(await apiRequest(`/api/skills?${query.toString()}`), "skills");
        if (!skills.length) {
            categoryNavigation.replaceChildren();
            return renderEmpty(container, "No matching skills yet. Try another search, or add yours to the community.");
        }
        currentUserId = Number((await apiRequest("/api/users/me")).id);
        const available = skills.filter((skill) => Number(skill.owner?.id) !== currentUserId);
        if (!available.length) {
            categoryNavigation.replaceChildren();
            return renderEmpty(container, "You’re the only one sharing those skills so far.");
        }
        renderSkillsByCategory(container, available);
    } catch (error) {
        categoryNavigation.replaceChildren();
        renderEmpty(container, `Unable to load skills: ${error.message}`);
    }
}

function createSkillCard(skill, options = {}) {
    const card = createElement("article", "skill-card");
    const tagLabel = options.owned
        ? (skill.type === "TEACH" ? "I can teach" : "I want to learn")
        : `${skill.type === "LEARN" ? "Wants to learn · " : ""}${skill.category || "Community skill"}`;
    const tag = createElement("span", "skill-tag", tagLabel);
    const title = createElement("h3", "", skill.name || "Untitled skill");
    const description = createElement("p", "skill-description", skill.description || "No description added yet.");
    card.append(tag, title, description);
    if (skill.owner?.demo && !options.owned) {
        card.appendChild(createElement("span", "demo-label", `DEMO SAMPLE · ${skill.owner.demoCode || "DEMO ACCOUNT"}`));
    }
    const metadata = createElement("p", "skill-meta");
    if (options.owned && skill.category) metadata.textContent = `Category · ${skill.category}`;
    else if (!options.owned) metadata.textContent = `Shared by ${skill.owner?.name || "a community member"}${skill.level ? ` · ${skill.level}` : ""}`;
    else if (skill.level) metadata.textContent = `Level · ${skill.level}`;
    if (metadata.textContent) card.appendChild(metadata);

    if (options.owned) {
        const actions = createElement("div", "card-actions");
        const edit = createElement("button", "btn btn-outline btn-small", "Edit");
        edit.type = "button";
        edit.addEventListener("click", () => editSkill(skill));
        const remove = createElement("button", "btn btn-danger btn-small", "Delete");
        remove.type = "button";
        remove.addEventListener("click", () => deleteSkill(skill));
        actions.append(edit, remove);
        card.appendChild(actions);
    } else {
        const actions = createElement("div", "card-actions");
        if (skill.owner?.id) {
            const profile = createElement("button", "btn btn-outline btn-small", "View profile");
            profile.type = "button";
            profile.addEventListener("click", () => openMemberProfile(skill.owner));
            actions.appendChild(profile);
            const request = createElement("button", "btn btn-small", skill.type === "LEARN" ? "Offer an exchange" : "Request an exchange");
            request.type = "button";
            request.addEventListener("click", () => sendRequest(skill));
            const message = createElement("button", "btn btn-outline btn-small", "Message");
            message.type = "button";
            message.addEventListener("click", () => openConversation(skill.owner));
            actions.append(request, message);
        } else {
            actions.appendChild(createElement("p", "empty-state", "Actions are unavailable because this listing has no member attached."));
        }
        card.appendChild(actions);
    }
    return card;
}

const memberProfileDialog = document.getElementById("memberProfileDialog");
const reviewForm = document.getElementById("reviewForm");
const closeMemberProfileDialog = document.getElementById("closeMemberProfileDialog");
if (closeMemberProfileDialog) closeMemberProfileDialog.addEventListener("click", () => memberProfileDialog.close());
if (memberProfileDialog) {
    memberProfileDialog.addEventListener("click", (event) => {
        if (event.target === memberProfileDialog) memberProfileDialog.close();
    });
}

async function openMemberProfile(user) {
    if (!user?.id || !memberProfileDialog || !reviewForm) return;
    activeReviewUserId = Number(user.id);
    const userId = activeReviewUserId;
    document.getElementById("memberProfileName").textContent = user.name || "Member profile";
    document.getElementById("memberProfileDetails").replaceChildren(createElement("p", "empty-state", "Loading profile…"));
    document.getElementById("memberReviewSummary").textContent = "";
    document.getElementById("memberReviewsList").replaceChildren(createElement("p", "empty-state", "Loading reviews…"));
    reviewForm.reset();
    setMessage("reviewMessage", "");
    reviewForm.hidden = currentUserId === userId;
    const chatButton = document.getElementById("memberProfileChat");
    chatButton.hidden = currentUserId === userId;
    chatButton.onclick = () => openConversation(user);
    if (!memberProfileDialog.open) memberProfileDialog.showModal();
    await Promise.all([loadMemberProfile(userId), loadMemberReviews(userId)]);
}

async function loadMemberProfile(userId) {
    const details = document.getElementById("memberProfileDetails");
    try {
        const user = await apiRequest(`/api/users/${userId}`);
        if (activeReviewUserId !== Number(userId)) return;
        document.getElementById("memberProfileName").textContent = user.name || "Community member";
        details.replaceChildren();
        details.appendChild(createMemberAvatar(user, "profile-dialog-avatar"));
        if (user.demo) details.appendChild(createElement("p", "demo-label", `DEMO SAMPLE · ${user.demoCode || "DEMO ACCOUNT"}`));
        const fields = [
            ["About", user.bio],
            ["Location", user.location],
            ["Can teach", user.skillsToTeach],
            ["Wants to learn", user.skillsToLearn]
        ];
        fields.forEach(([label, value]) => {
            if (!value) return;
            const row = createElement("p", "member-profile-row");
            row.append(createElement("strong", "", `${label}: `), document.createTextNode(value));
            details.appendChild(row);
        });
        if (!details.childElementCount) details.textContent = "This member hasn’t added profile details yet.";
    } catch (error) {
        if (activeReviewUserId !== Number(userId)) return;
        renderEmpty(details, `Unable to load this profile: ${error.message}`);
    }
}

async function loadMemberReviews(userId) {
    const list = document.getElementById("memberReviewsList");
    const summary = document.getElementById("memberReviewSummary");
    try {
        const reviews = getArray(await apiRequest(`/api/reviews/user/${userId}`), "reviews");
        if (activeReviewUserId !== Number(userId)) return;
        if (!reviews.length) {
            summary.textContent = "No reviews yet";
            return renderEmpty(list, "No community reviews have been shared yet.");
        }
        const ratings = reviews.map((review) => Number(review.rating)).filter((rating) => rating >= 1 && rating <= 5);
        const average = ratings.length ? (ratings.reduce((sum, rating) => sum + rating, 0) / ratings.length).toFixed(1) : "—";
        summary.textContent = `${average} average · ${reviews.length} review${reviews.length === 1 ? "" : "s"}`;
        list.replaceChildren(...reviews.map((review) => {
            const card = createElement("article", "review-item");
            const heading = createElement("div", "review-item-heading");
            const name = createElement("strong", "", review.reviewer?.name || "Community member");
            const rating = Math.max(0, Math.min(5, Number(review.rating) || 0));
            const stars = createElement("span", "review-stars", `${"★".repeat(rating)}${"☆".repeat(5 - rating)}`);
            stars.setAttribute("aria-label", `${rating} out of 5 stars`);
            heading.append(name, stars);
            card.appendChild(heading);
            card.appendChild(createElement("p", "review-comment", review.comment || "Rating only."));
            const date = review.createdAt ? new Date(review.createdAt) : null;
            if (date && !Number.isNaN(date.getTime())) card.appendChild(createElement("small", "review-date", date.toLocaleDateString()));
            return card;
        }));
    } catch (error) {
        if (activeReviewUserId !== Number(userId)) return;
        summary.textContent = "";
        renderEmpty(list, `Unable to load reviews: ${error.message}`);
    }
}

if (reviewForm) {
    reviewForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (!activeReviewUserId) return;
        const reviewedUserId = activeReviewUserId;
        if (currentUserId === reviewedUserId) {
            setMessage("reviewMessage", "You can’t review your own profile.");
            return;
        }
        const rating = Number(document.getElementById("reviewRating").value);
        if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
            setMessage("reviewMessage", "Choose a rating from 1 to 5.");
            return;
        }
        const submitButton = reviewForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("reviewMessage", "");
        try {
            await apiRequest("/api/reviews", {
                method: "POST",
                body: JSON.stringify({
                    reviewedUserId,
                    rating,
                    comment: document.getElementById("reviewComment").value.trim()
                })
            });
            if (activeReviewUserId === reviewedUserId) {
                reviewForm.reset();
                setMessage("reviewMessage", "Your review was submitted.", "success");
                await loadMemberReviews(reviewedUserId);
            }
        } catch (error) {
            if (activeReviewUserId === reviewedUserId) {
                setMessage("reviewMessage", `Unable to submit your review: ${error.message}`);
            }
        } finally {
            submitButton.disabled = false;
        }
    });
}

async function editSkill(skill) {
    const name = window.prompt("Skill name", skill.name || "");
    if (name === null) return;
    if (!name.trim()) {
        setMessage("skillMessage", "A skill name is required.");
        return;
    }
    const description = window.prompt("Description", skill.description || "");
    if (description === null) return;
    const category = window.prompt("Category (optional)", skill.category || "");
    if (category === null) return;
    const level = window.prompt("Experience level (optional)", skill.level || "");
    if (level === null) return;
    try {
        await apiRequest(`/api/skills/${skill.id}`, {
            method: "PUT",
            body: JSON.stringify({ name: name.trim(), description: description.trim(), category: category.trim(), level: level.trim() })
        });
        setMessage("skillMessage", "Skill updated.", "success");
        await Promise.all([loadMySkills(), loadSkills()]);
    } catch (error) {
        setMessage("skillMessage", error.message);
    }
}

async function deleteSkill(skill) {
    if (!window.confirm(`Remove “${skill.name}” from your skills?`)) return;
    try {
        await apiRequest(`/api/skills/${skill.id}`, { method: "DELETE" });
        setMessage("skillMessage", "Skill removed.", "success");
        await Promise.all([loadMySkills(), loadSkills()]);
    } catch (error) {
        setMessage("skillMessage", error.message);
    }
}

const requestDialog = document.getElementById("requestDialog");
const requestForm = document.getElementById("requestForm");
let activeRequestSkill = null;
const closeRequestDialog = document.getElementById("closeRequestDialog");
if (closeRequestDialog) closeRequestDialog.addEventListener("click", () => requestDialog.close());
if (requestDialog) {
    requestDialog.addEventListener("click", (event) => {
        if (event.target === requestDialog) requestDialog.close();
    });
    requestDialog.addEventListener("close", () => {
        activeRequestSkill = null;
        requestForm.reset();
        requestForm.hidden = false;
        setMessage("requestStatus", "");
    });
}

function sendRequest(skill) {
    if (!skill?.id || !skill.owner?.id || !requestDialog || !requestForm) {
        setMessage("skillMessage", "This listing is missing the details needed to send a request.");
        return;
    }
    activeRequestSkill = skill;
    requestForm.reset();
    requestForm.hidden = false;
    document.getElementById("requestDialogTitle").textContent =
        skill.type === "LEARN" ? "Offer a skill exchange" : "Request a skill exchange";
    requestForm.querySelector('button[type="submit"]').textContent =
        skill.type === "LEARN" ? "Send offer →" : "Send request →";
    document.getElementById("requestSkillSummary").textContent = skill.type === "LEARN"
        ? `${skill.owner.name || "A community member"} wants to learn ${skill.name || "this skill"}.`
        : `${skill.name || "This skill"} · shared by ${skill.owner.name || "a community member"}`;
    setMessage("requestStatus", "");
    if (!requestDialog.open) requestDialog.showModal();
    document.getElementById("requestMessage").focus();
}

if (requestForm) {
    requestForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const skill = activeRequestSkill;
        if (!skill) {
            setMessage("requestStatus", "Choose a skill listing before sending a request.");
            return;
        }
        const message = document.getElementById("requestMessage").value.trim();
        if (!message) {
            setMessage("requestStatus", "Write a short message to introduce your request.");
            return;
        }
        const submitButton = requestForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("requestStatus", "");
        try {
            await apiRequest("/api/requests", {
                method: "POST",
                body: JSON.stringify({
                    receiverId: skill.owner.id,
                    skillId: skill.id,
                    message
                })
            });
            if (activeRequestSkill === skill && requestDialog.open) {
                activeRequestSkill = null;
                requestForm.hidden = true;
                setMessage("requestStatus",
                    skill.type === "LEARN" ? "Your exchange offer was sent." : "Your exchange request was sent.",
                    "success");
            }
            await Promise.all([loadRequests(), loadNotifications()]);
        } catch (error) {
            if (activeRequestSkill === skill && requestDialog.open) {
                setMessage("requestStatus", `Unable to send the request: ${error.message}`);
            }
        } finally {
            submitButton.disabled = false;
        }
    });
}

const searchForm = document.getElementById("skillSearchForm");
if (searchForm) {
    searchForm.addEventListener("submit", (event) => {
        event.preventDefault();
        loadSkills();
    });
    document.getElementById("clearSearch").addEventListener("click", () => {
        searchForm.reset();
        loadSkills();
    });
    document.getElementById("skillTypeFilter").addEventListener("change", loadSkills);
}

const peopleSearchForm = document.getElementById("peopleSearchForm");
if (peopleSearchForm) {
    peopleSearchForm.addEventListener("submit", (event) => {
        event.preventDefault();
        loadPeople(document.getElementById("peopleSearch").value.trim());
    });
    document.getElementById("clearPeopleSearch").addEventListener("click", () => {
        peopleSearchForm.reset();
        loadPeople("");
    });
}

async function loadPeople(query) {
    const container = document.getElementById("peopleList");
    if (!container) return;
    container.replaceChildren(createElement("p", "empty-state", "Finding community members…"));
    try {
        const users = getArray(await apiRequest(`/api/users/search?query=${encodeURIComponent(query)}`), "users");
        if (!users.length) return renderEmpty(container, "No community members match that search.");
        container.replaceChildren(...users.map((user) => {
            const card = createElement("article", "skill-card member-card");
            const heading = createElement("div", "member-card-heading");
            heading.append(createMemberAvatar(user), createElement("h3", "", user.name || "Community member"));
            card.appendChild(heading);
            if (user.demo) card.appendChild(createElement("span", "demo-label", `DEMO SAMPLE · ${user.demoCode || "DEMO ACCOUNT"}`));
            const skills = [
                user.skillsToTeach ? `Can teach: ${user.skillsToTeach}` : "",
                user.skillsToLearn ? `Wants to learn: ${user.skillsToLearn}` : ""
            ].filter(Boolean);
            if (skills.length) card.appendChild(createElement("p", "skill-description", skills.join(" · ")));
            const actions = createElement("div", "card-actions");
            const profileButton = createElement("button", "btn btn-outline btn-small", "View profile");
            profileButton.type = "button";
            profileButton.addEventListener("click", () => openMemberProfile(user));
            const messageButton = createElement("button", "btn btn-small", "Message");
            messageButton.type = "button";
            messageButton.addEventListener("click", () => openConversation(user));
            actions.append(profileButton, messageButton);
            card.appendChild(actions);
            return card;
        }));
    } catch (error) {
        renderEmpty(container, `Unable to search people: ${error.message}`);
    }
}

async function loadRequests() {
    const receivedContainer = document.getElementById("receivedRequestsList");
    const sentContainer = document.getElementById("sentRequestsList");
    if (!receivedContainer || !sentContainer) return;
    try {
        const [result, me] = await Promise.all([
            apiRequest("/api/requests"),
            apiRequest("/api/users/me")
        ]);
        const requests = getArray(result, "requests");
        const received = requests.filter((request) => Number(request.receiver?.id) === Number(me.id));
        const sent = requests.filter((request) => Number(request.requester?.id) === Number(me.id));
        renderRequests(receivedContainer, received, true);
        renderRequests(sentContainer, sent, false);
    } catch (error) {
        renderEmpty(receivedContainer, `Unable to load requests: ${error.message}`);
        renderEmpty(sentContainer, `Unable to load requests: ${error.message}`);
    }
}

function renderRequests(container, requests, canRespond) {
    if (!requests.length) return renderEmpty(container, canRespond ? "No incoming requests at the moment." : "You haven’t sent any requests yet.");
    container.replaceChildren(...requests.map((request) => {
        const card = createElement("article", "request-card");
        const skillName = request.skill?.name || "Skill exchange";
        const otherUser = canRespond ? request.requester : request.receiver;
        const otherPerson = otherUser?.name;
        const title = createElement("h4", "", skillName);
        const details = createElement("p", "request-meta", `${canRespond ? "From" : "To"} ${otherPerson || "community member"} · ${request.status || "PENDING"}`);
        const message = createElement("p", "request-message", request.message || "No message included.");
        card.append(title, details, message);
        if (otherUser?.demo) card.appendChild(createElement("span", "demo-label", otherUser.demoCode || "DEMO SAMPLE"));
        if (canRespond && request.status === "PENDING") {
            const actions = createElement("div", "card-actions");
            ["ACCEPTED", "REJECTED"].forEach((status) => {
                const button = createElement("button", status === "ACCEPTED" ? "btn btn-small" : "btn btn-outline btn-small", status === "ACCEPTED" ? "Accept" : "Decline");
                button.type = "button";
                button.addEventListener("click", () => updateRequest(request.id, status));
                actions.appendChild(button);
            });
            card.appendChild(actions);
        }
        if (!canRespond && request.status === "PENDING") {
            const cancel = createElement("button", "btn btn-danger btn-small", "Cancel request");
            cancel.type = "button";
            cancel.addEventListener("click", () => cancelRequest(request.id));
            card.appendChild(cancel);
        }
        return card;
    }));
}

async function cancelRequest(requestId) {
    try {
        await apiRequest(`/api/requests/${requestId}`, { method: "DELETE" });
        await Promise.all([loadRequests(), loadNotifications()]);
    } catch (error) {
        window.alert(`Unable to cancel request: ${error.message}`);
    }
}

const avatarForm = document.getElementById("avatarForm");
if (avatarForm) {
    avatarForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const file = document.getElementById("avatarFile").files[0];
        if (!file) {
            setMessage("avatarMessage", "Choose a PNG or JPEG image first.");
            return;
        }
        if (!["image/png", "image/jpeg"].includes(file.type) || file.size > 5 * 1024 * 1024) {
            setMessage("avatarMessage", "Choose a PNG or JPEG image smaller than 5 MB.");
            return;
        }
        const submitButton = avatarForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("avatarMessage", "");
        try {
            const formData = new FormData();
            formData.append("avatar", file);
            const user = await apiRequest("/api/users/me/avatar", { method: "POST", body: formData });
            currentProfile = user;
            renderOwnAvatar(user);
            avatarForm.reset();
            setMessage("avatarMessage", "Your profile picture was saved.", "success");
        } catch (error) {
            setMessage("avatarMessage", `Unable to save profile picture: ${error.message}`);
        } finally {
            submitButton.disabled = false;
        }
    });
}

const passwordChangeForm = document.getElementById("passwordChangeForm");
if (passwordChangeForm) {
    passwordChangeForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const newPassword = document.getElementById("newPassword").value;
        if (newPassword !== document.getElementById("confirmNewPassword").value) {
            setMessage("passwordChangeMessage", "The new passwords do not match.");
            return;
        }
        const submitButton = passwordChangeForm.querySelector('button[type="submit"]');
        submitButton.disabled = true;
        setMessage("passwordChangeMessage", "");
        try {
            await apiRequest("/api/users/me/password", {
                method: "PUT",
                body: JSON.stringify({
                    currentPassword: document.getElementById("currentPassword").value,
                    newPassword
                })
            });
            passwordChangeForm.reset();
            setMessage("passwordChangeMessage", "Your password was updated.", "success");
        } catch (error) {
            setMessage("passwordChangeMessage", error.message);
        } finally {
            submitButton.disabled = false;
        }
    });
}

async function updateRequest(requestId, status) {
    try {
        await apiRequest(`/api/requests/${requestId}`, {
            method: "PATCH",
            body: JSON.stringify({ status })
        });
        await loadRequests();
    } catch (error) {
        window.alert(`Unable to update request: ${error.message}`);
    }
}

async function loadConversations() {
    const container = document.getElementById("conversationList");
    if (!container) return;
    const refreshButton = document.getElementById("refreshConversations");
    if (refreshButton) refreshButton.disabled = true;
    container.replaceChildren(createElement("p", "empty-state", "Loading conversations…"));
    try {
        const conversations = getArray(await apiRequest("/api/messages/conversations"), "conversations");
        if (!conversations.length) {
            return renderEmpty(container, "No conversations yet. Message someone from Explore skills to start a chat.");
        }
        container.replaceChildren(...conversations.map((conversation) => {
            const card = createElement("article", "request-card conversation-card");
            const heading = createElement("div", "conversation-heading");
            heading.append(createMemberAvatar({
                name: conversation.userName,
                profileImageUrl: conversation.userProfileImageUrl
            }), createElement("h4", "", conversation.userName || "Community member"));
            if (conversation.userDemo) {
                heading.appendChild(createElement("span", "demo-label", conversation.userDemoCode || "DEMO SAMPLE"));
            }
            if (Number(conversation.unreadCount) > 0) {
                heading.appendChild(createElement("span", "unread-count", String(conversation.unreadCount)));
            }
            card.appendChild(heading);
            const date = conversation.sentAt ? new Date(conversation.sentAt) : null;
            if (date && !Number.isNaN(date.getTime())) {
                card.appendChild(createElement("p", "conversation-meta", date.toLocaleString()));
            }
            card.appendChild(createElement("p", "conversation-preview", conversation.latestMessage || "Start a conversation."));
            const open = createElement("button", "btn btn-outline btn-small", "Open chat");
            open.type = "button";
            open.addEventListener("click", () => openConversation({
                id: conversation.userId,
                name: conversation.userName
            }));
            const actions = createElement("div", "card-actions");
            actions.appendChild(open);
            card.appendChild(actions);
            return card;
        }));
    } catch (error) {
        renderEmpty(container, `Unable to load conversations: ${error.message}`);
    } finally {
        if (refreshButton) refreshButton.disabled = false;
    }
}

const refreshConversationsButton = document.getElementById("refreshConversations");
if (refreshConversationsButton) {
    refreshConversationsButton.addEventListener("click", loadConversations);
}

const messageDialog = document.getElementById("messageDialog");
let activeMessageRecipient = null;
const closeMessageDialog = document.getElementById("closeMessageDialog");
if (closeMessageDialog) closeMessageDialog.addEventListener("click", () => messageDialog.close());
if (messageDialog) {
    messageDialog.addEventListener("close", () => {
        activeMessageRecipient = null;
    });
    messageDialog.addEventListener("click", (event) => {
        if (event.target === messageDialog) messageDialog.close();
    });
}
const refreshConversationButton = document.getElementById("refreshConversation");
if (refreshConversationButton) {
    refreshConversationButton.addEventListener("click", loadConversation);
}

async function openConversation(user) {
    if (!user?.id || !messageDialog) return;
    activeMessageRecipient = {
        id: Number(user.id),
        name: user.name || "member",
        profileImageUrl: user.profileImageUrl || null
    };
    document.getElementById("messageDialogTitle").textContent = `Chat with ${activeMessageRecipient.name}`;
    document.getElementById("messageHistory").replaceChildren(createElement("p", "empty-state", "Loading conversation…"));
    document.getElementById("messageContent").value = "";
    setMessage("messageStatus", "");
    if (!messageDialog.open) messageDialog.showModal();
    await loadConversation();
}

async function loadConversation() {
    const history = document.getElementById("messageHistory");
    const recipient = activeMessageRecipient;
    if (!recipient || !history) return;
    try {
        const messages = getArray(await apiRequest(`/api/messages/with/${recipient.id}`), "messages");
        if (activeMessageRecipient?.id !== recipient.id || !messageDialog.open) return;
        await loadConversations();
        if (!messages.length) return renderEmpty(history, "Say hello and start the conversation.");
        const user = await apiRequest("/api/users/me");
        if (activeMessageRecipient?.id !== recipient.id || !messageDialog.open) return;
        history.replaceChildren(...messages.map((message) => {
            const isMine = Number(message.sender?.id) === Number(user.id);
            const bubble = createElement("article", `message-bubble${isMine ? " message-mine" : ""}`);
            const sender = isMine ? user : message.sender;
            bubble.appendChild(createMemberAvatar(sender || recipient, "message-avatar"));
            const body = createElement("div", "message-bubble-body");
            body.appendChild(createElement("p", "", message.content || ""));
            const date = message.sentAt ? new Date(message.sentAt) : null;
            body.appendChild(createElement("small", "", `${isMine ? "You" : (message.sender?.name || recipient.name)}${date && !Number.isNaN(date.getTime()) ? ` · ${date.toLocaleString()}` : ""}`));
            bubble.appendChild(body);
            return bubble;
        }));
        history.scrollTop = history.scrollHeight;
    } catch (error) {
        if (activeMessageRecipient?.id === recipient.id && messageDialog.open) {
            renderEmpty(history, `Unable to load conversation: ${error.message}`);
        }
    }
}

const messageForm = document.getElementById("messageForm");
if (messageForm) {
    messageForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (!activeMessageRecipient) return;
        const textarea = document.getElementById("messageContent");
        const button = messageForm.querySelector('button[type="submit"]');
        const content = textarea.value.trim();
        const recipient = activeMessageRecipient;
        if (!content) {
            setMessage("messageStatus", "Write a message before sending.");
            return;
        }
        button.disabled = true;
        setMessage("messageStatus", "");
        try {
            await apiRequest("/api/messages", {
                method: "POST",
                body: JSON.stringify({ receiverId: recipient.id, content })
            });
            if (activeMessageRecipient?.id === recipient.id) {
                textarea.value = "";
                setMessage("messageStatus", "Message sent.", "success");
                await loadConversation();
            }
            await Promise.all([loadConversations(), loadNotifications()]);
        } catch (error) {
            if (activeMessageRecipient?.id === recipient.id) {
                setMessage("messageStatus", `Unable to send message: ${error.message}`);
            }
        } finally {
            button.disabled = false;
        }
    });
}

window.setInterval(() => {
    if (document.visibilityState !== "visible" || !getToken() || !document.getElementById("logoutBtn")) return;
    loadConversations();
    loadNotifications();
    if (messageDialog?.open) loadConversation();
}, 10000);

async function loadNotifications() {
    const container = document.getElementById("notificationsList");
    if (!container) return;
    try {
        const notifications = getArray(await apiRequest("/api/notifications"), "notifications");
        if (!notifications.length) return renderEmpty(container, "You’re all caught up. New requests and messages will show up here.");
        container.replaceChildren(...notifications.map((notification) => {
            const card = createElement("article", `request-card${notification.read ? "" : " notification-unread"}`);
            const text = createElement("p", "request-message", notification.message || "You have a new update.");
            const time = notification.createdAt ? new Date(notification.createdAt) : null;
            card.append(text);
            if (time && !Number.isNaN(time.getTime())) card.appendChild(createElement("small", "notification-time", time.toLocaleString()));
            if (!notification.read) {
                const markRead = createElement("button", "btn btn-outline btn-small", "Mark as read");
                markRead.type = "button";
                markRead.addEventListener("click", () => markNotificationRead(notification.id));
                card.appendChild(markRead);
            }
            return card;
        }));
    } catch (error) {
        renderEmpty(container, `Unable to load notifications: ${error.message}`);
    }
}

async function markNotificationRead(notificationId) {
    try {
        await apiRequest(`/api/notifications/${notificationId}/read`, { method: "PATCH" });
        await loadNotifications();
    } catch (error) {
        window.alert(`Unable to update notification: ${error.message}`);
    }
}

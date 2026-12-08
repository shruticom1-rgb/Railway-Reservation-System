const loginForm = document.querySelector('#loginForm');
const passwordInput = document.querySelector('#password');
const loginToast = document.querySelector('#loginToast');

document.querySelector('#togglePassword').addEventListener('click', (event) => {
    const isPassword = passwordInput.type === 'password';
    passwordInput.type = isPassword ? 'text' : 'password';
    event.currentTarget.textContent = isPassword ? '◉' : '◌';
    event.currentTarget.setAttribute('aria-label', isPassword ? 'Hide password' : 'Show password');
});

document.querySelector('#forgotPassword').addEventListener('click', () => showLoginToast('Password reset instructions will be sent to your email.'));
document.querySelector('#createAccount').addEventListener('click', () => {
    window.location.href = '/signup.html';
});

loginForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const username = document.querySelector('#username').value.trim();
    const password = passwordInput.value.trim();
    if (!loginForm.checkValidity()) {
        loginForm.reportValidity();
        return;
    }

    try {
        const response = await fetch('/api/users/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, password })
        });

        const result = await response.json();
        if (!response.ok || !result.success) {
            showLoginToast(result.message || 'Login failed. Please check your credentials.');
            return;
        }

        const authenticatedUsername = result.username?.trim();
        if (!authenticatedUsername) {
            showLoginToast('Login failed. Please try again.');
            return;
        }
        localStorage.setItem('railwayUsername', authenticatedUsername);
        showLoginToast(`Welcome back, ${authenticatedUsername}. Opening your dashboard...`);
        window.setTimeout(() => {
            window.location.href = '/';
        }, 650);
    } catch (error) {
        showLoginToast('Login service is unavailable. Please check the database connection.');
    }
});

function showLoginToast(message) {
    loginToast.textContent = message;
    loginToast.classList.add('show');
    window.setTimeout(() => loginToast.classList.remove('show'), 3200);
}

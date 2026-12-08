const signupForm = document.querySelector('#signupForm');
const signupToast = document.querySelector('#signupToast');

for (const toggle of document.querySelectorAll('.password-toggle')) {
    toggle.addEventListener('click', () => {
        const input = document.querySelector(`#${toggle.dataset.target}`);
        const isPassword = input.type === 'password';
        input.type = isPassword ? 'text' : 'password';
        toggle.textContent = isPassword ? '◉' : '◌';
        toggle.setAttribute('aria-label', isPassword ? 'Hide password' : 'Show password');
    });
}

signupForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const password = document.querySelector('#signupPassword').value;
    const confirmPassword = document.querySelector('#confirmPassword').value;
    const fullName = document.querySelector('#fullName').value.trim();
    const email = document.querySelector('#email').value.trim();
    const mobile = document.querySelector('#mobile').value.trim();
    const username = document.querySelector('#username').value.trim();

    if (password !== confirmPassword) {
        showSignupToast('Passwords do not match. Please check them and try again.');
        return;
    }
    if (!signupForm.checkValidity()) {
        signupForm.reportValidity();
        return;
    }

    try {
        const response = await fetch('/api/users/signup', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, password, fullName, email, mobile })
        });

        const result = await response.json();
        if (!response.ok || !result.success) {
            showSignupToast(result.message || 'Signup failed. Please try again.');
            return;
        }

        localStorage.setItem('railwayProfileUsername', username);
        showSignupToast('Account created. Opening the login page...');
        window.setTimeout(() => {
            window.location.href = '/login.html';
        }, 650);
    } catch (error) {
        showSignupToast('Signup service is unavailable. Please check the database connection.');
    }
});

function showSignupToast(message) {
    signupToast.textContent = message;
    signupToast.classList.add('show');
    window.setTimeout(() => signupToast.classList.remove('show'), 3200);
}

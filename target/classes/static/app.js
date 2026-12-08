const form = document.querySelector('#searchForm');
const dateInput = document.querySelector('#journeyDate');
const fromInput = document.querySelector('#from');
const toInput = document.querySelector('#to');
const resultsSection = document.querySelector('#resultsSection');
const results = document.querySelector('#results');
const resultCount = document.querySelector('#resultCount');
const toast = document.querySelector('#toast');
const routeForm = document.querySelector('#routeForm');
const routeFromInput = document.querySelector('#routeFrom');
const routeToInput = document.querySelector('#routeTo');
const routeResults = document.querySelector('#routeResults');
const treeTrainNumberInput = document.querySelector('#treeTrainNumber');
const treeSearchButton = document.querySelector('#treeSearchButton');
const treeSortedButton = document.querySelector('#treeSortedButton');
const treeResult = document.querySelector('#treeResult');

const signedInUsername = localStorage.getItem('railwayUsername');
const loginButton = document.querySelector('#loginButton');
if (signedInUsername) {
    document.body.classList.add('signed-in');
    document.querySelector('#dashboardGreeting').textContent = `WELCOME BACK, ${signedInUsername}`;
    loginButton.innerHTML = '<span aria-hidden="true">●</span> <span class="user-name"></span>';
    loginButton.querySelector('.user-name').textContent = signedInUsername;
    loginButton.title = 'Log out';
    loginButton.addEventListener('click', () => {
        localStorage.removeItem('railwayUsername');
        window.location.reload();
    });
} else {
    loginButton.addEventListener('click', () => {
        window.location.href = '/login.html';
    });
}

function showToast(message) { toast.textContent = message; toast.classList.add('show'); setTimeout(() => toast.classList.remove('show'), 3200); }

if (routeForm) {
    routeForm.addEventListener('submit', async (event) => {
        event.preventDefault();
        const from = routeFromInput.value.trim();
        const to = routeToInput.value.trim();

        if (!from || !to || from.toLowerCase() === to.toLowerCase()) {
            showToast('Choose two different stations to find a route.');
            return;
        }

        const button = routeForm.querySelector('.route-search-button');
        button.disabled = true;
        button.textContent = 'SEARCHING...';

        try {
            const response = await fetch(`/api/trains/shortest-route?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
            if (!response.ok) throw new Error('Route search failed');
            const routeData = await response.json();
            renderShortestRoute(routeData);
        } catch {
            routeResults.innerHTML = '<div class="route-result-card"><div class="route-result-top"><h3 class="route-result-title">No route available</h3></div><p class="route-meta">The shortest route service is temporarily unavailable. Please try again.</p></div>';
            showToast('Unable to calculate the route right now.');
        } finally {
            button.disabled = false;
            button.textContent = 'Find Shortest Route';
        }
    });
}

async function searchTrainByNumber(trainNumber) {
    const value = (trainNumber || '').trim();
    if (!value) {
        treeResult.innerHTML = '<p class="tree-empty">Please enter a train number to search.</p>';
        return;
    }

    try {
        const response = await fetch(`/api/trains/tree/search?trainNumber=${encodeURIComponent(value)}`);
        if (!response.ok) {
            const data = await response.json().catch(() => ({}));
            const message = data.error || 'Train not found. Please check the train number and try again.';
            treeResult.innerHTML = `<p class="tree-error">${message}</p>`;
            return;
        }

        const train = await response.json();
        const selectedClass = document.querySelector('#travelClass')?.value || 'All Classes';
        const fares = Object.entries(train.fares || { 'All Classes': train.fare });
        treeResult.innerHTML = `
            <div class="tree-train-card">
                <h3>${train.trainName}</h3>
                <div class="tree-train-meta">
                    <div class="meta-item"><span class="meta-label">Train Number</span><span class="meta-value">${train.trainNumber}</span></div>
                    <div class="meta-item"><span class="meta-label">Source</span><span class="meta-value">${train.sourceStation}</span></div>
                    <div class="meta-item"><span class="meta-label">Destination</span><span class="meta-value">${train.destinationStation}</span></div>
                    <div class="meta-item"><span class="meta-label">Departure</span><span class="meta-value">${train.departure}</span></div>
                    <div class="meta-item"><span class="meta-label">Arrival</span><span class="meta-value">${train.arrival}</span></div>
                </div>
                <div class="tree-fares">
                    <span class="meta-label">Fare Options</span>
                    <div class="tree-fare-options">
                        ${fares.map(([fareClass, fare]) => `
                            <div class="fare-option${fareClass === selectedClass ? ' selected' : ''}">
                                <small>${fareClass}</small>
                                <strong>₹${Number(fare).toLocaleString('en-IN')}</strong>
                            </div>
                        `).join('')}
                    </div>
                </div>
            </div>
        `;
    } catch (error) {
        treeResult.innerHTML = '<p class="tree-error">Unable to fetch train details right now. Please try again.</p>';
        showToast('Train lookup failed. Please try again.');
    }
}

async function viewSortedTrains() {
    try {
        const response = await fetch('/api/trains/tree/sorted');
        if (!response.ok) {
            const data = await response.json().catch(() => ({}));
            const message = data.error || 'Unable to load trains in sorted order.';
            treeResult.innerHTML = `<p class="tree-error">${message}</p>`;
            return;
        }

        const trains = await response.json();
        if (!Array.isArray(trains) || trains.length === 0) {
            treeResult.innerHTML = '<p class="tree-empty">No trains available in the BST.</p>';
            return;
        }

        treeResult.innerHTML = `
            <div class="tree-train-card">
                <h3>Sorted Train List</h3>
                <ul class="tree-list">
                    ${trains.map(train => `
                        <li>
                            ${train.trainNumber} · ${train.trainName}
                            <small>${train.sourceStation} → ${train.destinationStation} · ₹${Number(train.fare).toLocaleString('en-IN')}</small>
                        </li>
                    `).join('')}
                </ul>
            </div>
        `;
    } catch (error) {
        treeResult.innerHTML = '<p class="tree-error">Unable to load the sorted train list right now.</p>';
        showToast('Sorted tree data is unavailable right now.');
    }
}

if (treeSearchButton) {
    treeSearchButton.addEventListener('click', () => searchTrainByNumber(treeTrainNumberInput.value));
}

if (treeSortedButton) {
    treeSortedButton.addEventListener('click', viewSortedTrains);
}

if (treeTrainNumberInput) {
    treeTrainNumberInput.addEventListener('keydown', (event) => {
        if (event.key === 'Enter') {
            searchTrainByNumber(treeTrainNumberInput.value);
        }
    });
}

function renderShortestRoute(data) {
    if (!data || !data.found) {
        const errorMessage = data && data.message ? data.message : 'No route found between these stations.';
        routeResults.innerHTML = `
            <div class="route-result-card">
                <div class="route-result-top">
                    <h3 class="route-result-title">No route found</h3>
                    <span class="route-distance">0 km</span>
                </div>
                <div class="route-meta">${errorMessage}</div>
                <div class="route-status no-route">No valid path</div>
            </div>
        `;
        return;
    }

    const route = Array.isArray(data.route) ? data.route : [];
    const routeHtml = route.map((station, index) => {
        const isLast = index === route.length - 1;
        return `<span>${station}</span>${isLast ? '' : '<span class="arrow">→</span>'}`;
    }).join('');

    routeResults.innerHTML = `
        <div class="route-result-card">
            <div class="route-result-top">
                <h3 class="route-result-title">Shortest Route</h3>
                <span class="route-distance">${data.totalDistance} km</span>
            </div>
            <div class="route-path">${routeHtml}</div>
            <div class="route-status">Route found</div>
        </div>
    `;
}

if (form) {
    const today = new Date();
    const localDate = new Date(today.getTime() - today.getTimezoneOffset() * 60000).toISOString().split('T')[0];
    dateInput.min = localDate;
    dateInput.value = localDate;

    document.querySelector('#swapButton').addEventListener('click', () => {
        [fromInput.value, toInput.value] = [toInput.value, fromInput.value];
    });

    document.querySelector('#menuButton').addEventListener('click', () => showToast('Use the navigation links to explore the dashboard.'));

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const from = fromInput.value.trim();
        const to = toInput.value.trim();
        if (from.toLowerCase() === to.toLowerCase()) {
            showToast('Choose two different stations to search.');
            return;
        }

        const button = form.querySelector('.search-button');
        button.disabled = true;
        button.innerHTML = '<span>◌</span> SEARCHING...';
        const travelClass = document.querySelector('#travelClass').value;
        const params = new URLSearchParams({ from, to, date: dateInput.value, passengers: document.querySelector('#passengers').value, travelClass });
        let trains = [];
        try {
            const response = await fetch(`/api/trains/search?${params}`);
            if (!response.ok) throw new Error('Search failed');
            trains = await response.json();
        } catch {
            trains = [];
        }
        renderResults(trains, from, to);
        button.disabled = false;
        button.innerHTML = '<span>⌕</span> SEARCH TRAINS';
    });

    function renderResults(trains, from, to) {
        resultsSection.classList.add('show');
        const suggestion = trains.find(train => train.routeType === 'graph' || Array.isArray(train.suggestedRoute));
        const directTrains = trains.filter(train => train.routeType !== 'graph' && !Array.isArray(train.suggestedRoute));
        resultCount.textContent = `${directTrains.length} trains found · ${from} to ${to}`;
        const travelClass = document.querySelector('#travelClass').value;
        results.innerHTML = directTrains.length ? directTrains.map(train => {
            const hours = Math.floor(Number(train.durationMinutes) / 60);
            const minutes = Number(train.durationMinutes) % 60;
            const fareOptions = Object.entries(train.fares || { [travelClass]: train.fare })
                .map(([fareClass, fare]) => `<span class="fare-option${fareClass === travelClass ? ' selected' : ''}"><small>${fareClass}</small><strong>₹${Number(fare).toLocaleString('en-IN')}</strong></span>`)
                .join('');
            return `<article class="train-card"><div class="train-meta"><strong>${train.trainName}</strong><small>${train.trainNumber} · ${train.availableSeats} seats available</small><div class="times"><span>${formatTime(train.departure)}</span><span></span><span>${formatTime(train.arrival)}</span></div><small>${hours}h ${minutes}m journey</small></div><div class="train-fare"><div class="fare-options">${fareOptions}</div><small class="fare-note">${travelClass} · per adult</small><button class="book-button" data-train="${train.trainNumber}">BOOK NOW</button></div></article>`;
        }).join('') : '<p>No direct trains found for this route.</p>';
        if (suggestion) {
            const route = Array.isArray(suggestion.suggestedRoute) ? suggestion.suggestedRoute : [];
            const routeText = route.length ? route.join(' → ') : 'No route available';
            const distance = Number(suggestion.totalDistance || 0);
            results.innerHTML += `<article class="train-card"><div class="train-meta"><strong>Suggested Route</strong><small>${routeText}</small><div class="times"><span>Total Distance</span><span></span><span>${distance} km</span></div><small>Connection route only, not a bookable train.</small></div></article>`;
        }
        if (!directTrains.length && !suggestion) {
            results.innerHTML = '<p>No direct trains found for this route.</p>';
        }
        results.querySelectorAll('.book-button').forEach(button => button.addEventListener('click', () => bookTrain(button.dataset.train)));
        resultsSection.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    async function bookTrain(trainNumber) {
        const username = localStorage.getItem('railwayUsername');
        if (!username) {
            window.location.href = '/login.html';
            return;
        }
        const params = new URLSearchParams({
            checkout: '1',
            trainNumber,
            journeyDate: dateInput.value,
            passengers: document.querySelector('#passengers').value,
            travelClass: document.querySelector('#travelClass').value
        });
        window.location.href = `/bookings.html?${params}`;
    }

    function formatTime(time) { return String(time).slice(0, 5); }
}

const bookingList = document.querySelector('#bookingList');
const toast = document.querySelector('#bookingToast');
const username = localStorage.getItem('railwayUsername');
const bookingOwner = document.querySelector('#bookingOwner');
const checkoutSection = document.querySelector('#checkoutSection');
const checkoutParams = new URLSearchParams(window.location.search);
const checkoutMode = checkoutParams.get('checkout') === '1';
let bookings = [];

if (username) bookingOwner.textContent = `Reservations for ${username}`;
if (checkoutMode) {
    initializeCheckout();
} else {
    loadBookings();
}

document.querySelector('#accountButton').addEventListener('click', () => {
    localStorage.removeItem('railwayUsername');
    localStorage.removeItem('railwayProfileUsername');
    window.location.href = '/login.html';
});

function renderBookings() {
    if (!bookings.length) {
        bookingList.innerHTML = '<div class="empty-bookings"><h2>No bookings yet</h2><p>Find a train and your confirmed tickets will appear here.</p><a href="/#trains">Search trains</a></div>';
        return;
    }
    bookingList.innerHTML = bookings.map((booking, index) => `<article class="booking-card"><div><div class="booking-title"><h2>${booking.trainName || 'Train reservation'}</h2><span>${booking.trainNumber}</span></div><div class="booking-route"><div><small>Passenger</small><strong>${booking.passengerName}</strong></div><span></span><div><small>Journey date</small><strong>${booking.journeyDate}</strong></div></div><div class="booking-details"><div>Booked by<strong>${booking.username || username}</strong></div><div>Class<strong>${booking.travelClass || 'All Classes'}</strong></div><div>Passengers<strong>${booking.passengerCount}</strong></div><div>Seats<strong>${booking.seats && booking.seats.length ? booking.seats.join(', ') : 'Waiting list'}</strong></div><div>Fare<strong>₹${Number(booking.fare || 0).toLocaleString('en-IN')}</strong></div></div></div><div class="booking-actions"><button class="booking-pnr" data-pnr="${booking.pnr}" type="button">${booking.pnr}</button><span class="booking-status">${booking.status}</span><button class="cancel-button" data-index="${index}" data-pnr="${booking.pnr}">CANCEL TICKET</button></div></article>`).join('');
    bookingList.querySelectorAll('.cancel-button').forEach(button => button.addEventListener('click', () => cancelBooking(button.dataset.pnr, Number(button.dataset.index))));
    bookingList.querySelectorAll('.booking-pnr').forEach(button => button.addEventListener('click', () => {
        const pnr = button.dataset.pnr;
        window.location.href = `/pnr.html?pnr=${encodeURIComponent(pnr)}`;
    }));
}

async function loadBookings() {
    if (!username) {
        bookingList.innerHTML = '<div class="empty-bookings"><h2>Sign in to view bookings</h2><p>Your reservations are stored securely in the booking database.</p><a href="/login.html">Sign in</a></div>';
        return;
    }
    try {
        const response = await fetch(`/api/reservations?username=${encodeURIComponent(username)}`);
        if (!response.ok) throw new Error('Could not load bookings');
        bookings = await response.json();
        renderBookings();
    } catch {
        bookingList.innerHTML = '<div class="empty-bookings"><h2>Bookings unavailable</h2><p>Connect to the booking database and try again.</p></div>';
    }
}

async function initializeCheckout() {
    bookingList.hidden = true;
    document.querySelector('#bookingEyebrow').textContent = 'DEMO CHECKOUT';
    document.querySelector('#bookingTitle').textContent = 'Complete Booking';
    bookingOwner.textContent = 'Review passenger details and payment before confirming.';
    document.querySelector('#bookingActionLink').textContent = 'Back to train search';
    checkoutSection.hidden = false;

    if (!username) {
        showCheckoutMessage('Sign in before starting a booking.', 'error');
        return;
    }

    const trainNumber = checkoutParams.get('trainNumber') || '';
    if (!trainNumber.trim()) {
        showCheckoutMessage('No train was selected. Return to train search and choose a train.', 'error');
        return;
    }

    try {
        const response = await fetch(`/api/trains/tree/search?trainNumber=${encodeURIComponent(trainNumber.trim())}`);
        const train = await response.json();
        if (!response.ok) {
            showCheckoutMessage(train.error || 'Selected train could not be found.', 'error');
            return;
        }

        checkoutTrain = train;
        renderCheckoutTrain(train);
        initializeCheckoutFields();
        checkoutSection.querySelector('#checkoutForm').hidden = false;
        checkoutSection.querySelector('#checkoutSubmit').disabled = false;
    } catch {
        showCheckoutMessage('Train details are unavailable. Please try again.', 'error');
    }
}

let checkoutTrain = null;
let paymentIdempotencyKey = crypto.randomUUID();

function renderCheckoutTrain(train) {
    const summary = document.querySelector('#checkoutTrainSummary');
    summary.replaceChildren();
    const title = document.createElement('h3');
    title.textContent = `${train.trainName} (${train.trainNumber})`;
    const route = document.createElement('p');
    route.textContent = `${train.sourceStation} to ${train.destinationStation} · ${train.departure} to ${train.arrival}`;
    const availability = document.createElement('small');
    availability.textContent = `${train.availableSeats} seats currently available`;
    summary.append(title, route, availability);
}

function initializeCheckoutFields() {
    const today = new Date();
    const localToday = new Date(today.getTime() - today.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
    const journeyDate = document.querySelector('#checkoutJourneyDate');
    journeyDate.min = localToday;
    const requestedDate = checkoutParams.get('journeyDate') || localToday;
    journeyDate.value = requestedDate >= localToday ? requestedDate : localToday;

    const requestedPassengers = checkoutParams.get('passengers') || '1';
    document.querySelector('#checkoutPassengers').value = ['1', '2', '3', '4', '5', '6'].includes(requestedPassengers)
        ? requestedPassengers : '1';
    const requestedClass = checkoutParams.get('travelClass') || 'All Classes';
    const travelClass = document.querySelector('#checkoutTravelClass');
    travelClass.value = [...travelClass.options].some(option => option.value === requestedClass)
        ? requestedClass : 'All Classes';
    document.querySelector('#checkoutPassengerName').value =
        localStorage.getItem('railwayProfileUsername') || username;

    document.querySelector('#checkoutPassengers').addEventListener('change', () => {
        rotatePaymentKey();
        updateFareSummary();
    });
    travelClass.addEventListener('change', () => {
        rotatePaymentKey();
        updateFareSummary();
    });
    journeyDate.addEventListener('change', rotatePaymentKey);
    document.querySelector('#checkoutPassengerName').addEventListener('input', rotatePaymentKey);
    document.querySelectorAll('input[name="paymentMethod"]').forEach(input => {
        input.addEventListener('change', updatePaymentMethodFields);
    });
    document.querySelector('#checkoutForm').addEventListener('submit', submitDemoPayment);

    updateFareSummary();
    updatePaymentMethodFields();
}

function rotatePaymentKey() {
    paymentIdempotencyKey = crypto.randomUUID();
}

function updateFareSummary() {
    const selectedClass = document.querySelector('#checkoutTravelClass').value;
    const unitFare = Number(checkoutTrain.fares?.[selectedClass] ?? checkoutTrain.fare);
    const passengerCount = Number(document.querySelector('#checkoutPassengers').value);
    document.querySelector('#checkoutUnitFare').textContent = formatCurrency(unitFare);
    document.querySelector('#checkoutPassengerCount').textContent = String(passengerCount);
    document.querySelector('#checkoutTotalFare').textContent = formatCurrency(unitFare * passengerCount);
}

function updatePaymentMethodFields() {
    const method = document.querySelector('input[name="paymentMethod"]:checked').value;
    const isUpi = method === 'UPI';
    const isCard = method === 'CARD';
    document.querySelector('#upiDetails').hidden = !isUpi;
    document.querySelector('#cardDetails').hidden = !isCard;
    document.querySelector('#demoUpiId').required = isUpi;
    document.querySelector('#demoCardNumber').required = isCard;
    document.querySelector('#demoCardExpiry').required = isCard;
    document.querySelector('#demoCardCvv').required = isCard;
    document.querySelector('#simulateFailureControl').hidden = method === 'CASH';
    document.querySelector('#checkoutSubmit').textContent = method === 'CASH'
        ? 'Confirm Cash Booking' : 'Pay Now';
}

async function submitDemoPayment(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const message = document.querySelector('#paymentMessage');
    message.hidden = true;
    if (!form.checkValidity()) {
        form.reportValidity();
        return;
    }

    const method = document.querySelector('input[name="paymentMethod"]:checked').value;
    let paymentDetailsValidated = method === 'CASH';
    if (method === 'UPI') {
        const upi = document.querySelector('#demoUpiId').value.trim();
        paymentDetailsValidated = /^[^\s@]+@[^\s@]+$/.test(upi);
        if (!paymentDetailsValidated) {
            showCheckoutMessage('Enter a valid demo UPI ID, such as demo@upi.', 'error');
            return;
        }
    }
    if (method === 'CARD') {
        const number = document.querySelector('#demoCardNumber').value.replace(/\s/g, '');
        const expiry = document.querySelector('#demoCardExpiry').value.trim();
        const cvv = document.querySelector('#demoCardCvv').value.trim();
        const expiryMatch = /^(0[1-9]|1[0-2])\/(\d{2})$/.exec(expiry);
        let expiryIsCurrent = false;
        if (expiryMatch) {
            const expiryDate = new Date(2000 + Number(expiryMatch[2]), Number(expiryMatch[1]), 0, 23, 59, 59);
            expiryIsCurrent = expiryDate >= new Date();
        }
        paymentDetailsValidated = /^\d{13,19}$/.test(number)
            && expiryIsCurrent && /^\d{3,4}$/.test(cvv);
        if (!paymentDetailsValidated) {
            showCheckoutMessage('Check the demo card number, future expiry date (MM/YY), and CVV.', 'error');
            return;
        }
    }

    const button = document.querySelector('#checkoutSubmit');
    button.disabled = true;
    button.textContent = method === 'CASH' ? 'Confirming...' : 'Processing demo payment...';
    try {
        const response = await fetch('/api/reservations/pay', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                idempotencyKey: paymentIdempotencyKey,
                trainNumber: checkoutTrain.trainNumber,
                username,
                passengerName: document.querySelector('#checkoutPassengerName').value.trim(),
                passengers: Number(document.querySelector('#checkoutPassengers').value),
                journeyDate: document.querySelector('#checkoutJourneyDate').value,
                travelClass: document.querySelector('#checkoutTravelClass').value,
                paymentMethod: method,
                paymentDetailsValidated,
                simulateFailure: method !== 'CASH' && document.querySelector('#simulatePaymentFailure').checked
            })
        });
        const result = await response.json();
        if (!response.ok || !result.success) {
            showCheckoutMessage(result.message || 'Payment was not completed. Check the details and retry.', 'error');
            return;
        }
        renderCheckoutConfirmation(result);
    } catch {
        showCheckoutMessage('The demo payment service is unavailable. No booking was confirmed; please retry.', 'error');
    } finally {
        document.querySelector('#demoUpiId').value = '';
        document.querySelector('#demoCardNumber').value = '';
        document.querySelector('#demoCardExpiry').value = '';
        document.querySelector('#demoCardCvv').value = '';
        if (!document.querySelector('#checkoutConfirmation').hidden) return;
        button.disabled = false;
        updatePaymentMethodFields();
    }
}

function renderCheckoutConfirmation(result) {
    document.querySelector('#checkoutContent').hidden = true;
    const confirmation = document.querySelector('#checkoutConfirmation');
    confirmation.replaceChildren();
    const heading = document.createElement('h2');
    heading.textContent = 'Booking Confirmed';
    const message = document.createElement('p');
    message.className = 'confirmation-message';
    message.textContent = result.message;
    const details = document.createElement('dl');
    details.className = 'confirmation-details';
    const values = [
        ['PNR', result.pnr], ['Train', `${result.trainNumber} · ${result.trainName}`],
        ['Journey date', result.journeyDate], ['Passenger', `${result.passengerName} · ${result.passengerCount}`],
        ['Payment method', result.paymentMethod], ['Payment status', result.paymentStatus],
        ['Total fare', formatCurrency(Number(result.totalFare ?? result.fare * result.passengerCount))]
    ];
    values.forEach(([label, value]) => {
        const item = document.createElement('div');
        const term = document.createElement('dt');
        term.textContent = label;
        const description = document.createElement('dd');
        description.textContent = String(value ?? '');
        item.append(term, description);
        details.append(item);
    });
    const pnrLink = document.createElement('a');
    pnrLink.className = 'confirmation-link';
    pnrLink.href = `/pnr.html?pnr=${encodeURIComponent(result.pnr)}`;
    pnrLink.textContent = 'View PNR status';
    const bookingsLink = document.createElement('a');
    bookingsLink.className = 'confirmation-link secondary';
    bookingsLink.href = '/bookings.html';
    bookingsLink.textContent = 'View My Bookings';
    confirmation.append(heading, message, details, pnrLink, bookingsLink);
    confirmation.hidden = false;
    confirmation.scrollIntoView({ behavior: 'smooth', block: 'center' });
}

function formatCurrency(amount) {
    return `₹${Number(amount).toLocaleString('en-IN')}`;
}

function showCheckoutMessage(text, kind) {
    const message = document.querySelector('#paymentMessage');
    message.textContent = text;
    message.className = `payment-message ${kind}`;
    message.hidden = false;
}

async function cancelBooking(pnr, index) {
    try {
        const response = await fetch(`/api/reservations/${pnr}?username=${encodeURIComponent(username)}`, { method: 'DELETE' });
        if (!response.ok) throw new Error('Cancellation failed');
    } catch {
        showToast('Cancellation could not be completed.');
        return;
    }
    bookings.splice(index, 1);
    renderBookings();
    showToast(`${pnr} cancelled successfully.`);
}

function showToast(message) { toast.textContent = message; toast.classList.add('show'); window.setTimeout(() => toast.classList.remove('show'), 3200); }

// The whole page. It has no rules of its own: the apps decide what each person can see and do.

const $ = id => document.getElementById(id);
const show = (id, visible = true) => $(id).hidden = !visible;

let settings;
let getLogin;        // gives the Authorization header for each request
let logOut;
let conversationId = null;

start().catch(showProblem);

async function start() {
	settings = await (await fetch('/page/settings')).json();
	if (settings.auth0) {
		await useAuth0();
	} else {
		useTestUsers();
	}
}

// ---- Logging in ----

async function useAuth0() {
	const home = location.origin + '/';
	const client = await auth0.createAuth0Client({
		domain: settings.auth0.domain,
		clientId: settings.auth0.clientId,
		// Tokens are only kept in memory, so other scripts and later visitors can't find them
		useRefreshTokens: true,
		authorizationParams: { audience: settings.auth0.audience, redirect_uri: home }
	});
	getLogin = async () => 'Bearer ' + await client.getTokenSilently();
	logOut = () => client.logout({ logoutParams: { returnTo: home } });
	$('log-in').onclick = () => client.loginWithRedirect().catch(showProblem);

	// Auth0 sends people back here with a code in the address
	if (location.search.includes('state=')) {
		try {
			await client.handleRedirectCallback();
		} catch (problem) {
			showProblem(problem);
		}
		history.replaceState(null, '', '/');
	}

	if (await client.isAuthenticated()) {
		await openPage();
	} else {
		show('welcome');
		show('log-in');
	}
}

/** Only on your own computer, where the apps use the made-up users. */
function useTestUsers() {
	show('welcome');
	show('test-log-in');
	logOut = () => location.reload();
	$('test-log-in').onsubmit = event => {
		event.preventDefault();
		const { username, password } = event.target.elements;
		getLogin = async () => 'Basic ' + btoa(username.value + ':' + password.value);
		openPage().catch(showProblem);
	};
}

async function openPage() {
	const me = await call('/page/me');
	hideProblem();
	show('welcome', false);
	$('name').textContent = me.name + (me.role === 'staff' ? ' (staff)' : '');
	$('log-out').onclick = logOut;
	show('who');
	show(me.role);
	await (me.role === 'staff' ? loadClaims() : loadPayments());
}

// ---- Calling the apps ----

async function call(path, { method = 'GET', body, app = '' } = {}) {
	const headers = { Authorization: await getLogin() };
	if (body) headers['Content-Type'] = 'application/json';
	const response = await fetch(app + path, { method, headers, body: body && JSON.stringify(body), credentials: 'omit' });
	if (!response.ok) {
		const details = await response.json().catch(() => ({}));
		if (response.status === 401) throw new Error('That login didn\'t work. Please try again.');
		throw new Error(details.detail || 'Something went wrong. Please try again.');
	}
	return response.json();
}

const callPayments = (path, options) => call(path, { ...options, app: settings.paymentServiceUrl });

// ---- Customers ----

async function loadPayments() {
	const payments = await callPayments('/payments');
	$('payments').replaceChildren(...payments.map(paymentItem));
}

function paymentItem(payment) {
	const refunded = payment.refunded > 0 ? ` · ${money(payment.refunded, payment.currency)} refunded` : '';
	const history = add('ol');
	const details = add('details', {}, add('summary', { textContent: 'What happened' }), history);
	details.ontoggle = async () => {
		if (!details.open) return;
		try {
			const events = await callPayments(`/payments/${payment.paymentId}/timeline`);
			history.replaceChildren(...events.map(event => add('li', { textContent: `${when(event.at)}: ${event.detail}` })));
		} catch (problem) {
			showProblem(problem);
		}
	};
	return add('li', { className: 'item' },
		add('div', { className: 'row' },
			add('span', { className: 'amount', textContent: money(payment.amount, payment.currency) }),
			add('span', { className: payment.status === 'FAILED' ? 'bad' : 'soft', textContent: readable(payment.status) })),
		add('div', { className: 'soft', textContent: `${payment.orderReference} · ${when(payment.createdAt)}${refunded}` }),
		details);
}

$('ask').onsubmit = async event => {
	event.preventDefault();
	const box = $('message');
	const button = event.submitter ?? $('ask').querySelector('button');
	const message = box.value.trim();
	if (!message || button.disabled) return;

	addMessage('mine', message);
	const reply = addMessage('theirs', 'Looking into it…');
	box.value = '';
	button.disabled = true;
	try {
		const answer = await call('/support/chat', { method: 'POST', body: { conversationId, message } });
		conversationId = answer.conversationId;
		reply.textContent = answer.reply;
		await loadPayments();
	} catch (problem) {
		reply.textContent = problem.message;
		reply.classList.add('bad');
		box.value = message;
	} finally {
		button.disabled = false;
		reply.scrollIntoView({ block: 'nearest' });
		box.focus();
	}
};

// Enter sends, Shift and Enter starts a new line
$('message').onkeydown = event => {
	if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
		event.preventDefault();
		$('ask').requestSubmit();
	}
};

function addMessage(from, text) {
	const message = add('div', { className: `message ${from}`, textContent: text });
	$('messages').append(message);
	message.scrollIntoView({ block: 'nearest' });
	return message;
}

// ---- Staff ----

$('refresh').onclick = () => loadClaims().catch(showProblem);

async function loadClaims() {
	const claims = await callPayments('/refund-claims');
	const facts = await Promise.all(claims.map(claim => callPayments(`/refund-claims/${claim.id}/facts`)));
	show('no-claims', claims.length === 0);
	$('claims').replaceChildren(...claims.map((claim, i) => claimItem(claim, facts[i])));
}

function claimItem(claim, facts) {
	const payment = facts.paymentsForThisOrder.find(payment => payment.paymentId === claim.paymentId);
	const amount = money(claim.amount, payment.currency);
	const others = facts.paymentsForThisOrder.length - 1;
	const refunded = facts.paymentsForThisOrder.reduce((total, payment) => total + payment.refunded, 0);

	const buttons = add('div', { className: 'buttons' });
	const button = (text, className, action) => {
		const button = add('button', { textContent: text, className });
		button.onclick = async () => {
			buttons.querySelectorAll('button').forEach(each => each.disabled = true);
			try {
				hideProblem();
				await action();
			} catch (problem) {
				showProblem(problem);
			}
			await loadClaims().catch(showProblem);
		};
		return button;
	};

	const decide = decision => callPayments(`/refund-claims/${claim.id}/${decision}`, { method: 'POST' });
	buttons.append(
		button('Approve', '', async () => {
			if (confirm(`Refund ${amount}? The money is paid straight away.`)) await decide('approve');
		}),
		button('Reject', 'quiet', async () => {
			if (confirm(`Reject this refund of ${amount}?`)) await decide('reject');
		}),
		button(claim.recommendation ? 'Ask Claude again' : 'Ask Claude for advice', 'quiet',
			() => call(`/refund-claims/${claim.id}/review`, { method: 'POST' })));

	const item = add('li', { className: 'item' },
		add('div', { className: 'row' },
			add('span', { className: 'amount', textContent: amount }),
			add('span', { className: 'soft', textContent: `Asked ${when(claim.createdAt)}` })),
		add('p', { textContent: `“${claim.reason}”` }),
		add('div', { className: 'soft', textContent: `${payment.orderReference} · paid ${money(payment.amount, payment.currency)}`
			+ ` · ${money(payment.refundable, payment.currency)} can still be refunded`
			+ (others > 0 ? ` · ${others} other payment${others > 1 ? 's' : ''} for this order` : '') }));
	if (refunded > 0) {
		item.append(add('p', { className: 'warning', textContent: `${money(refunded, payment.currency)} already refunded on this order` }));
	}
	if (claim.recommendation) {
		item.append(add('div', { className: 'advice' },
			add('strong', { textContent: `Claude's advice: ${readable(claim.recommendation)}. ` }),
			claim.recommendationReason));
	}
	item.append(buttons);
	return item;
}

// ---- Small helpers ----

/** Text is always added as text, never as HTML, so a message can't run code on this page. */
function add(tag, properties = {}, ...children) {
	const element = Object.assign(document.createElement(tag), properties);
	element.append(...children);
	return element;
}

function money(amount, currency) {
	return new Intl.NumberFormat('en-GB', { style: 'currency', currency }).format(amount);
}

function when(time) {
	return new Date(time).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
}

function readable(code) {
	return code[0] + code.slice(1).toLowerCase();
}

function showProblem(problem) {
	$('problem').textContent = problem.message;
	show('problem');
}

function hideProblem() {
	show('problem', false);
}

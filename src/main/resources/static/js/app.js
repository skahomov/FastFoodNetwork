(function () {
    'use strict';

    const SUCCESS_TIMEOUT = 5000;
    const ERROR_TIMEOUT = 9000;

    function flashArea() {
        return document.getElementById('flash-area');
    }

    function armFlash(node) {
        if (!node || node.dataset.timerArmed === 'true') {
            return;
        }
        node.dataset.timerArmed = 'true';
        const timeout = node.classList.contains('flash--error') ? ERROR_TIMEOUT : SUCCESS_TIMEOUT;
        window.setTimeout(() => {
            if (node.isConnected) {
                node.remove();
            }
        }, timeout);
    }

    function initFlash(root) {
        if (!root) {
            return;
        }
        root.querySelectorAll('.flash').forEach(armFlash);
    }

    function showFlash(type, message) {
        const area = flashArea();
        if (!area) {
            return;
        }
        const node = document.createElement('div');
        node.className = 'flash ' + (type === 'error' ? 'flash--error' : 'flash--success');
        node.textContent = message;
        area.appendChild(node);
        armFlash(node);
    }

    /* Подтверждение опасных действий ------------------------------------- */

    let dialog;

    function confirmDialog() {
        if (dialog) {
            return dialog;
        }
        dialog = document.createElement('dialog');
        dialog.className = 'confirm-dialog';
        dialog.innerHTML = '<form method="dialog">'
            + '<h2>Подтвердите действие</h2>'
            + '<p class="confirm-dialog__text"></p>'
            + '<div class="actions actions--end">'
            + '<button class="btn btn--secondary" value="cancel" type="submit">Отмена</button>'
            + '<button class="btn btn--primary" value="confirm" type="submit">Подтвердить</button>'
            + '</div></form>';
        document.body.appendChild(dialog);
        return dialog;
    }

    function askConfirm(message) {
        if (typeof HTMLDialogElement === 'undefined') {
            return Promise.resolve(window.confirm(message));
        }
        const element = confirmDialog();
        element.querySelector('.confirm-dialog__text').textContent = message;
        return new Promise(resolve => {
            let answered = false;
            const finish = value => {
                if (answered) {
                    return;
                }
                answered = true;
                element.removeEventListener('close', onClose);
                resolve(value);
            };
            const onClose = () => finish(element.returnValue === 'confirm');
            element.addEventListener('close', onClose);
            element.returnValue = 'cancel';
            element.showModal();
        });
    }

    /* Количество: целая часть кнопками, дробная — с клавиатуры ------------ */

    function parseQty(value) {
        const normalized = String(value == null ? '' : value).replace(',', '.').trim();
        const parsed = Number.parseFloat(normalized);
        return Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
    }

    function splitQty(value) {
        const safe = Math.max(0, Math.round(parseQty(value) * 100) / 100);
        let whole = Math.floor(safe);
        let frac = Math.round((safe - whole) * 100);
        if (frac >= 100) {
            whole += 1;
            frac = 0;
        }
        return {whole, frac};
    }

    function padFraction(value) {
        return String(value).replace(/\D/g, '').slice(0, 2).padEnd(2, '0');
    }

    function enhanceQuantity(input) {
        if (!input || input.dataset.qtyReady === 'true') {
            return;
        }
        input.dataset.qtyReady = 'true';

        const min = Number.parseFloat(input.getAttribute('min') || '0') || 0;
        const initial = splitQty(input.value);
        const label = input.getAttribute('aria-label') || 'Количество';

        const wrapper = document.createElement('div');
        wrapper.className = 'qty-input';
        wrapper.dataset.qtyGroup = 'true';
        wrapper.dataset.min = String(min);

        const minus = document.createElement('button');
        minus.type = 'button';
        minus.className = 'qty-input__btn';
        minus.textContent = '−';
        minus.setAttribute('aria-label', 'Уменьшить целую часть');

        const whole = document.createElement('input');
        whole.type = 'text';
        whole.className = 'qty-input__whole';
        whole.inputMode = 'numeric';
        whole.autocomplete = 'off';
        whole.value = String(initial.whole);
        whole.setAttribute('aria-label', label + ': целая часть');

        const separator = document.createElement('span');
        separator.className = 'qty-input__sep';
        separator.textContent = ',';

        const fraction = document.createElement('input');
        fraction.type = 'text';
        fraction.className = 'qty-input__frac';
        fraction.inputMode = 'numeric';
        fraction.autocomplete = 'off';
        fraction.maxLength = 2;
        fraction.value = String(initial.frac).padStart(2, '0');
        fraction.setAttribute('aria-label', label + ': дробная часть');

        const plus = document.createElement('button');
        plus.type = 'button';
        plus.className = 'qty-input__btn';
        plus.textContent = '+';
        plus.setAttribute('aria-label', 'Увеличить целую часть');

        const hidden = document.createElement('input');
        hidden.type = 'hidden';
        hidden.name = input.name;
        if (input.id) {
            hidden.id = input.id;
        }
        hidden.value = initial.whole + '.' + String(initial.frac).padStart(2, '0');
        hidden.setAttribute('value', hidden.value);

        wrapper.append(minus, whole, separator, fraction, plus, hidden);
        input.replaceWith(wrapper);

        const sync = () => {
            const wholeValue = Math.max(0, Number.parseInt(whole.value || '0', 10) || 0);
            const fracValue = Number.parseInt(padFraction(fraction.value), 10);
            hidden.value = wholeValue + '.' + String(fracValue).padStart(2, '0');
            wrapper.dataset.value = hidden.value;
        };

        const normalize = () => {
            const minimumWhole = Math.floor(min);
            let wholeValue = Number.parseInt(whole.value || '0', 10);
            if (!Number.isFinite(wholeValue) || wholeValue < minimumWhole) {
                wholeValue = minimumWhole;
            }
            whole.value = String(wholeValue);
            fraction.value = padFraction(fraction.value);
            sync();
        };

        minus.addEventListener('click', () => {
            const minimumWhole = Math.floor(min);
            const current = Number.parseInt(whole.value || '0', 10) || 0;
            const next = Math.max(minimumWhole, current - 1);
            whole.value = String(next);
            if (min > 0 && next === 0 && padFraction(fraction.value) === '00') {
                fraction.value = '01';
            }
            normalize();
        });

        plus.addEventListener('click', () => {
            const current = Number.parseInt(whole.value || '0', 10) || 0;
            whole.value = String(current + 1);
            normalize();
        });

        whole.addEventListener('input', () => {
            whole.value = whole.value.replace(/\D/g, '').slice(0, 9);
            sync();
        });
        whole.addEventListener('blur', normalize);

        fraction.addEventListener('input', () => {
            fraction.value = fraction.value.replace(/\D/g, '').slice(0, 2);
            sync();
        });
        fraction.addEventListener('focus', () => fraction.select());
        fraction.addEventListener('blur', normalize);
    }

    function enhanceQuantities(root) {
        (root || document).querySelectorAll('input[data-qty-input]').forEach(enhanceQuantity);
    }

    function syncQuantities(root) {
        (root || document).querySelectorAll('.qty-input').forEach(wrapper => {
            const hidden = wrapper.querySelector('input[type="hidden"]');
            const parts = splitQty(hidden.value);
            wrapper.querySelector('.qty-input__whole').value = String(parts.whole);
            wrapper.querySelector('.qty-input__frac').value = String(parts.frac).padStart(2, '0');
        });
    }

    function quantityIsValid(form) {
        for (const wrapper of form.querySelectorAll('.qty-input')) {
            const hidden = wrapper.querySelector('input[type="hidden"]');
            const min = Number.parseFloat(wrapper.dataset.min || '0') || 0;
            const value = parseQty(hidden.value);
            if (value < min) {
                showFlash('error', min > 0 ? 'Количество должно быть больше нуля' : 'Укажите корректное количество');
                wrapper.querySelector('.qty-input__whole').focus();
                return false;
            }
        }
        return true;
    }

    /* Обновление страницы без перезагрузки -------------------------------- */

    function regionMap(root) {
        const map = new Map();
        if (!root) {
            return map;
        }
        root.querySelectorAll('[data-region]').forEach(region => {
            map.set(region.dataset.region, region);
        });
        return map;
    }

    function applyPage(doc) {
        const newMain = doc.querySelector('main.page');
        const currentMain = document.querySelector('main.page');
        if (!newMain || !currentMain) {
            return;
        }

        const nextRegions = regionMap(newMain);
        const currentRegions = regionMap(currentMain);

        currentRegions.forEach((region, key) => {
            const next = nextRegions.get(key);
            if (!next) {
                region.remove();
                return;
            }
            if (next.dataset.fingerprint === undefined) {
                return;
            }
            if (region.dataset.fingerprint === next.dataset.fingerprint) {
                return;
            }
            const replacement = document.importNode(next, true);
            region.replaceWith(replacement);
            enhanceQuantities(replacement);
        });

        const incomingFlash = doc.getElementById('flash-area');
        const currentFlash = flashArea();
        if (incomingFlash && currentFlash) {
            currentFlash.innerHTML = incomingFlash.innerHTML;
            initFlash(currentFlash);
        }
    }

    function resetForm(form) {
        if (!form || !form.isConnected) {
            return;
        }
        form.reset();
        window.setTimeout(() => syncQuantities(form), 0);
    }

    async function submitForm(form, submitter) {
        if (form.dataset.busy === 'true') {
            return;
        }
        if (!quantityIsValid(form)) {
            return;
        }

        const method = (form.getAttribute('method') || 'get').toUpperCase();
        const action = form.getAttribute('action') || window.location.href;
        const url = new URL(action, window.location.href);
        const body = new FormData(form);

        const options = {
            method,
            credentials: 'same-origin',
            headers: {'Accept': 'text/html', 'X-Requested-With': 'fetch'}
        };

        if (method === 'GET') {
            const params = new URLSearchParams();
            body.forEach((value, key) => params.append(key, value));
            url.search = params.toString();
        }
        else {
            options.body = body;
        }

        const buttons = Array.from(form.querySelectorAll('button[type="submit"], button:not([type])'));
        form.dataset.busy = 'true';
        form.setAttribute('aria-busy', 'true');
        buttons.forEach(button => { button.disabled = true; });
        if (submitter && submitter.focus) {
            submitter.dataset.hadFocus = 'true';
        }

        try {
            const response = await fetch(url, options);
            if (!response.ok) {
                throw new Error('HTTP ' + response.status);
            }
            const html = await response.text();
            const doc = new DOMParser().parseFromString(html, 'text/html');
            if (!doc.querySelector('main.page')) {
                window.location.assign(response.url || url.toString());
                return;
            }
            applyPage(doc);
            if (method === 'GET') {
                window.history.replaceState(null, '', response.url || url.toString());
            }
            else if (form.isConnected) {
                resetForm(form);
            }
        }
        catch (error) {
            showFlash('error', 'Не удалось выполнить действие. Проверьте соединение и попробуйте ещё раз.');
        }
        finally {
            if (form.isConnected) {
                form.dataset.busy = 'false';
                form.removeAttribute('aria-busy');
                buttons.forEach(button => { button.disabled = false; });
            }
        }
    }

    document.addEventListener('submit', async event => {
        const form = event.target;
        if (!(form instanceof HTMLFormElement) || !form.matches('form[data-ajax]')) {
            return;
        }
        event.preventDefault();

        if (form.dataset.busy === 'true') {
            return;
        }

        const message = form.dataset.confirm;
        if (message) {
            const confirmed = await askConfirm(message);
            if (!confirmed) {
                return;
            }
        }
        await submitForm(form, event.submitter);
    });

    document.addEventListener('reset', event => {
        const form = event.target;
        if (form instanceof HTMLFormElement) {
            window.setTimeout(() => syncQuantities(form), 0);
        }
    }, true);

    document.addEventListener('DOMContentLoaded', () => {
        initFlash(flashArea());
        enhanceQuantities(document);
    });

    enhanceQuantities(document);
})();

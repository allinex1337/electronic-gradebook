'use strict';

const app = document.querySelector('#app');
const dialog = document.querySelector('#dialog');
const notice = document.querySelector('#notice');
const teacher = document.body.dataset.teacher === 'true';
const csrfHeader = document.querySelector('meta[name="csrf-header"]').content;
const csrfToken = document.querySelector('meta[name="csrf-token"]').content;
const state = { book: null, booksPage: 0, rowsPage: 0 };
let drawId = 0;
let noticeTimer;

function el(tag, attrs = {}, ...children) {
    const element = document.createElement(tag);
    for (const [key, value] of Object.entries(attrs)) {
        if (value === null || value === undefined || value === false) continue;
        if (key.startsWith('on')) element.addEventListener(key.slice(2), value);
        else element.setAttribute(key, value === true ? '' : value);
    }
    for (const child of children.flat(Infinity)) {
        if (child !== null && child !== undefined) element.append(child instanceof Node ? child : String(child));
    }
    return element;
}

function button(label, action, className = '', disabled = false) {
    return el('button', { type: 'button', class: 'button ' + className, disabled, onclick: action }, label);
}

async function api(path, method = 'GET', data) {
    const headers = { Accept: 'application/json' };
    if (method !== 'GET') headers[csrfHeader] = csrfToken;
    if (data !== undefined) headers['Content-Type'] = 'application/json';
    const response = await fetch('/api/books' + path, { method, headers, body: JSON.stringify(data) });
    if (response.status === 401) {
        location.assign('/login');
        throw new Error('Сессия завершилась. Войдите снова.');
    }
    if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        const failure = new Error(error.message || (response.status === 403
            ? 'Действие недоступно. При необходимости обновите страницу.' : 'Не удалось выполнить запрос.'));
        failure.status = response.status;
        throw failure;
    }
    return response.status === 204 ? undefined : response.json();
}

function notify(text) {
    clearTimeout(noticeTimer);
    notice.textContent = text;
    noticeTimer = setTimeout(() => { notice.textContent = ''; }, 3800);
}

function showError(error) { notify(error.message); }

function title(text, details, actions) {
    return el('div', { class: 'heading' },
        el('div', {}, el('h1', {}, text), el('p', { class: 'muted' }, details)), actions);
}

function pageBar(page, navigate, noun) {
    if (page.pages < 2) return null;
    return el('div', { class: 'pagination', 'aria-label': 'Страницы' },
        el('span', { class: 'muted' }, noun + ' · Страница ' + (page.page + 1) + ' из ' + page.pages),
        el('div', { class: 'pagination-controls' },
            button('Предыдущая', () => navigate(page.page - 1), '', page.page === 0),
            button('Следующая', () => navigate(page.page + 1), '', page.page + 1 >= page.pages)));
}

function changePage(bookId, updateHistory = true) {
    if (dialog.open) dialog.close();
    state.book = bookId;
    state.rowsPage = 0;
    if (updateHistory) history.pushState({}, '', bookId ? '?book=' + bookId : '/');
    return render();
}

function queryBook() {
    const value = new URLSearchParams(location.search).get('book');
    return value && /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value)) ? Number(value) : null;
}

async function render() {
    const ticket = ++drawId;
    app.setAttribute('aria-busy', 'true');
    try {
        if (state.book) {
            const data = await api('/' + state.book + '?page=' + state.rowsPage);
            if (ticket !== drawId) return;
            state.rowsPage = data.rows.page;
            const previous = app.querySelector('.table-wrap');
            const left = previous?.dataset.book === String(data.book.id) ? previous.scrollLeft : 0;
            app.replaceChildren(bookView(data));
            app.querySelector('.table-wrap').scrollLeft = left;
        } else {
            const data = await api('?page=' + state.booksPage);
            if (ticket !== drawId) return;
            state.booksPage = data.page;
            app.replaceChildren(listView(data));
        }
    } catch (error) {
        if (ticket !== drawId) return;
        app.replaceChildren(el('p', { class: 'error', role: 'alert' }, error.message),
            button('К списку ведомостей', () => changePage(null)));
    } finally {
        if (ticket === drawId) app.setAttribute('aria-busy', 'false');
    }
}

function listView(page) {
    const cards = page.items.map(book => el('a', {
        class: 'book-card', href: '?book=' + book.id,
        onclick: event => {
            if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
            event.preventDefault();
            changePage(book.id);
        }
    }, el('h2', {}, book.subject), el('p', { class: 'muted' }, metadata(book)),
    el('span', { class: 'card-link' }, teacher ? 'Открыть ведомость →' : 'Посмотреть оценки →')));

    return el('section', {},
        title(teacher ? 'Мои ведомости' : 'Мои результаты',
            teacher ? 'Выберите предмет, чтобы выставить оценки.' : 'Выберите предмет, чтобы посмотреть свои оценки.',
            teacher ? button('Создать ведомость', () => editBook(null), 'primary') : null),
        cards.length ? el('div', { class: 'cards' }, cards) : el('div', { class: 'panel empty' },
            teacher ? 'Ведомостей пока нет.' : 'Вас пока не добавили ни в одну ведомость.'),
        pageBar(page, next => { state.booksPage = next; render(); }, 'Ведомости'));
}

function metadata(book) { return 'Группа ' + book.groupName + ' · Семестр ' + book.semester; }

function bookView(data) {
    const { book, editable, works, rows } = data;
    const back = el('a', { href: '/', class: 'back', onclick: event => {
        if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        changePage(null);
    } }, teacher ? '← Мои ведомости' : '← Мои результаты');

    const bookActions = editable ? el('div', { class: 'toolbar' },
        button('История', () => openHistory(book.id)),
        el('a', { href: '/api/books/' + book.id + '/export', class: 'button' }, 'Экспорт CSV')) : null;

    const tableActions = editable ? el('div', { class: 'toolbar', style: 'margin-bottom: 12px' },
        button('Добавить студента', () => addStudent(book).catch(showError), 'primary'),
        button('Добавить работу', () => editWork(book, null), '', works.length >= 100),
        button('Настроить веса', () => editWeights(book, works), '', !works.length),
        button('Изменить ведомость', () => editBook(book)),
        button('Удалить ведомость', () => confirmAction('Удалить ведомость?',
            '«' + book.subject + '», ' + metadata(book) + '. Все оценки, работы и история будут удалены.', async () => {
                await mutate(book, '', 'DELETE');
                await changePage(null);
                notify('Ведомость удалена.');
            }), 'danger')) : null;

    const total = works.reduce((sum, work) => sum + (work.weight ?? 0), 0);
    const hints = [];
    if (!works.length) {
        hints.push(editable ? 'Добавьте работу, чтобы выставить оценки.' : 'Работ пока нет.');
    } else if (total !== 100 || works.some(work => work.weight == null)) {
        hints.push(editable
            ? 'Итог пока не рассчитан. Нажмите «Настроить веса» и распределите 100% между всеми работами.'
            : 'Итог появится, когда преподаватель настроит веса работ и выставит все оценки.');
    } else if (rows.items.some(row => row.finalGrade == null)) {
        hints.push('Итог рассчитывается, когда у студента есть оценки за все работы.');
    }
    if (editable && works.length >= 100) hints.push('Достигнут предел в 100 работ.');
    const heads = works.map(work => el('th', { scope: 'col' }, work.title,
        el('small', {}, dateText(work.dueDate) + (work.weight == null ? ' · вес не задан' : ' · ' + work.weight + '%')),
        editable ? el('button', { type: 'button', class: 'mini', onclick: () => editWork(book, work) }, 'Изменить') : null));
    const body = rows.items.map(row => el('tr', {},
        el('th', { scope: 'row' }, row.student.name,
            editable ? el('div', {}, el('button', { type: 'button', class: 'mini danger',
                onclick: () => confirmAction('Удалить студента?', row.student.name + ' — оценки и комментарии этого студента будут удалены из ведомости.',
                    () => save(book, '/students/' + row.student.id, 'DELETE', undefined, 'Студент удалён.'))
            }, 'Удалить')) : null),
        row.cells.map((cell, index) => {
            const label = (cell.value ?? '—') + (cell.comment ? ' •' : '');
            const work = works[index];
            return el('td', {}, editable
                ? el('button', { type: 'button', class: 'cell-button',
                    'aria-label': row.student.name + ', ' + work.title + ', оценка ' + (cell.value ?? 'не выставлена'),
                    title: cell.comment || 'Изменить оценку', onclick: () => editCell(book, row, work, cell)
                }, label)
                : [el('strong', {}, cell.value ?? '—'), cell.comment
                    ? el('div', { class: 'cell-note', style: 'white-space: normal; min-width: 140px' }, cell.comment) : null]);
        }),
        el('td', {}, row.score == null ? '—' : row.score.toLocaleString('ru-RU', { minimumFractionDigits: 2, maximumFractionDigits: 2 })),
        el('td', {}, row.finalGrade == null ? '—' : el('span', { class: 'grade-final' }, row.finalGrade))));

    const table = el('table', { 'aria-label': 'Оценки: ' + book.subject },
        el('thead', {}, el('tr', {}, el('th', { scope: 'col', class: 'student-names' }, 'Студент'),
            heads, el('th', { scope: 'col' }, 'Баллы'), el('th', { scope: 'col' }, 'Итог'))),
        el('tbody', {}, body.length ? body : el('tr', {}, el('td', { colspan: works.length + 3, class: 'empty muted' },
            'В эту ведомость пока не добавили студентов.'))));

    return el('section', {}, back, title(book.subject, metadata(book) + (editable ? ' · ' + rows.total + ' в списке' : ''), bookActions),
        tableActions, hints.length ? el('p', { class: 'book-hint muted' }, hints.join(' ')) : null, el('div', { class: 'panel' }, el('div', { class: 'table-wrap', 'data-book': book.id, tabindex: '0' }, table),
            pageBar(rows, next => { state.rowsPage = next; render(); }, 'Студенты')));
}

function dateText(iso) { return iso.split('-').reverse().join('.'); }
function field(label, control) { return el('label', {}, label, control); }
function input(name, value, attrs = {}) { return el('input', { name, value, ...attrs }); }

function formDialog({ title: caption, content, submit, label = 'Сохранить', extra }) {
    const error = el('p', { class: 'error', role: 'alert' });
    const close = button('Отмена', () => dialog.close());
    const confirm = el('button', { type: 'submit', class: 'button primary' }, label);
    const actions = el('div', { class: 'dialog-actions' }, extra, close, confirm);
    const form = el('form', {}, content, error, actions);
    form.addEventListener('submit', async event => {
        event.preventDefault();
        if (confirm.disabled) return;
        confirm.disabled = true;
        close.disabled = true;
        error.textContent = '';
        try {
            await submit(new FormData(form));
            if (form.isConnected) dialog.close();
        } catch (failure) {
            error.textContent = failure.message;
            if (failure.status === 409) {
                await render();
                const reload = button('Закрыть и открыть заново', () => dialog.close());
                actions.replaceChildren(reload);
            }
        } finally {
            confirm.disabled = false;
            close.disabled = false;
        }
    });
    openDialog(caption, form);
}

function openDialog(caption, body) {
    dialog.replaceChildren(el('h2', { id: 'dialog-title' }, caption), body);
    if (!dialog.open) dialog.showModal();
}

function confirmAction(caption, info, action) {
    formDialog({ title: caption, content: el('p', {}, info), label: 'Удалить', submit: action });
}

function mutate(book, path, method, payload) {
    return api('/' + book.id + path + '?revision=' + book.revision, method, payload);
}

async function save(book, path, method, payload, message = 'Изменения сохранены.') {
    await mutate(book, path, method, payload);
    await render();
    notify(message);
}

function editBook(book) {
    formDialog({
        title: book ? 'Изменить ведомость' : 'Создать ведомость',
        content: [
            field('Предмет', input('subject', book?.subject || '', { required: true, maxlength: 100 })),
            field('Группа', input('groupName', book?.groupName || '', { required: true, maxlength: 20 })),
            field('Семестр', input('semester', book?.semester || 1, { type: 'number', required: true, min: 1, max: 12 }))
        ],
        submit: async fields => {
            const payload = Object.fromEntries(fields);
            payload.semester = Number(payload.semester);
            if (book) await save(book, '', 'PUT', payload);
            else {
                const created = await api('', 'POST', payload);
                await changePage(created.id);
                notify('Ведомость создана.');
            }
        }
    });
}

async function addStudent(book) {
    const ticket = drawId;
    const students = await api('/' + book.id + '/available-students');
    if (ticket !== drawId || dialog.open) return;
    if (!students.length) { notify('Все доступные студенты уже добавлены.'); return; }
    formDialog({ title: 'Добавить студента', label: 'Добавить',
        content: field('Студент', el('select', { name: 'student', required: true },
            students.map(student => el('option', { value: student.id }, student.name)))),
        submit: fields => save(book, '/students/' + fields.get('student'), 'PUT', undefined, 'Студент добавлен.')
    });
}

function editWork(book, work) {
    formDialog({ title: work ? 'Изменить работу' : 'Добавить работу',
        content: [
            field('Название', input('title', work?.title || '', { required: true, maxlength: 100 })),
            field('Дата', input('dueDate', work?.dueDate || '', { type: 'date', required: true, min: '1900-01-01', max: '2100-12-31' }))
        ],
        extra: work ? button('Удалить работу', () => confirmAction('Удалить работу?',
            '«' + work.title + '» — будут удалены оценки и комментарии всех студентов за эту работу.', () => save(book, '/works/' + work.id, 'DELETE', undefined, 'Работа удалена.')), 'danger') : null,
        submit: fields => save(book, '/works' + (work ? '/' + work.id : ''), work ? 'PUT' : 'POST', Object.fromEntries(fields))
    });
}

function editCell(book, row, work, cell) {
    const choices = [null, 2, 3, 4, 5].map(value => el('option', {
        value: value ?? '', selected: value === cell.value
    }, value ?? 'Без оценки'));
    formDialog({ title: 'Изменить оценку',
        content: [
            el('p', { class: 'muted' }, row.student.name + ' · ' + work.title),
            field('Оценка', el('select', { name: 'value' }, choices)),
            field('Комментарий', el('textarea', { name: 'comment', rows: 3, maxlength: 500 }, cell.comment))
        ],
        submit: fields => save(book, '/students/' + row.student.id + '/works/' + work.id, 'PUT', {
            value: fields.get('value') === '' ? null : Number(fields.get('value')), comment: fields.get('comment')
        })
    });
}

function editWeights(book, works) {
    const status = el('p', { class: 'weight-status', role: 'status' });
    const controls = works.map(work => input(String(work.id), work.weight ?? '',
        { type: 'number', required: true, min: 1, max: 100, oninput: updateTotal }));

    function updateTotal() {
        const sum = controls.reduce((total, control) => total + (control.valueAsNumber || 0), 0);
        const valid = controls.every(control => control.validity.valid);
        const difference = Math.round((100 - sum) * 100) / 100;
        let message = 'Сумма весов — ' + (100 - difference).toLocaleString('ru-RU') + '%. ';
        if (difference > 0) message += 'Осталось распределить ' + difference.toLocaleString('ru-RU') + '%.';
        else if (difference < 0) message += 'Уменьшите сумму на ' + (-difference).toLocaleString('ru-RU') + '%.';
        else if (!valid) message += 'Заполните все поля целыми числами от 1 до 100.';
        else message += 'Можно сохранить.';
        status.textContent = message;
        status.classList.toggle('success', valid && sum === 100);
        return valid && sum === 100;
    }

    function distribute() {
        const base = Math.floor(100 / controls.length);
        const remainder = 100 % controls.length;
        controls.forEach((control, index) => {
            control.value = base + (index < remainder ? 1 : 0);
        });
        updateTotal();
    }

    updateTotal();
    formDialog({ title: 'Настроить веса',
        content: [el('p', { class: 'muted' }, 'Каждой работе нужен целый вес от 1 до 100%.'),
            button('Распределить поровну', distribute), status,
            works.map((work, index) => field(work.title + ' · ' + dateText(work.dueDate) + ', %', controls[index]))],
        submit: fields => {
            if (!updateTotal()) throw new Error('Для сохранения сумма весов должна быть равна 100%.');
            const weights = Object.fromEntries(Array.from(fields, ([key, value]) => [key, Number(value)]));
            return save(book, '/weights', 'PUT', weights);
        }
    });
}

async function openHistory(bookId, page = 0) {
    const historyView = el('section', {}, el('p', { class: 'muted' }, 'Загрузка…'));
    openDialog('История оценок', historyView);
    try {
        const historyRows = await api('/' + bookId + '/history?page=' + page);
        const rows = historyRows.items.map(item => el('tr', {}, [
            new Date(item.at).toLocaleString('ru-RU'), item.author, item.student, item.work, item.before ?? '—', item.after ?? '—'
        ].map(value => el('td', {}, value))));
        historyView.replaceChildren(rows.length ? el('div', { class: 'history-scroll' }, el('table', { 'aria-label': 'История оценок' },
            el('thead', {}, el('tr', {}, ['Дата', 'Автор', 'Студент', 'Работа', 'Было', 'Стало']
                .map(label => el('th', { scope: 'col' }, label)))), el('tbody', {}, rows)))
            : el('p', {}, 'Оценки ещё не изменялись.'),
        pageBar(historyRows, next => openHistory(bookId, next), 'История'),
        el('div', { class: 'dialog-actions' }, button('Закрыть', () => dialog.close())));
    } catch (error) {
        historyView.replaceChildren(el('p', { class: 'error', role: 'alert' }, error.message),
            button('Закрыть', () => dialog.close()));
    }
}

window.addEventListener('popstate', () => changePage(queryBook(), false));
changePage(queryBook(), false);


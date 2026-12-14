(() => {
    const nav = document.querySelector('.panel-nav');
    if (!nav) return;
    const tabs = Array.from(nav.querySelectorAll('a[href^="#"]'));
    const panels = tabs.map(tab => document.getElementById(tab.hash.slice(1)));
    const mobile = window.matchMedia('(max-width: 900px)');
    const menu = document.createElement('button');
    menu.type = 'button';
    menu.className = 'outline-button panel-menu';
    nav.id = 'pannelli-disponibili';
    menu.setAttribute('aria-controls', nav.id);
    const fold = () => {
        menu.hidden = !mobile.matches;
        nav.hidden = mobile.matches;
        menu.setAttribute('aria-expanded', String(!nav.hidden));
    };
    nav.before(menu);
    menu.addEventListener('click', () => {
        nav.hidden = !nav.hidden;
        menu.setAttribute('aria-expanded', String(!nav.hidden));
    });
    mobile.addEventListener('change', fold);
    nav.addEventListener('click', event => { if (mobile.matches && event.target.closest('a')) fold(); });
    const activate = () => {
        const index = Math.max(0, tabs.findIndex(tab => tab.hash === location.hash));
        menu.textContent = 'Pannelli · ' + (tabs[index]?.textContent || 'Panoramica');
        tabs.forEach((tab, i) => {
            tab.setAttribute('aria-current', i === index ? 'page' : 'false');
            if (panels[i]) panels[i].hidden = i !== index;
        });
    };
    window.addEventListener('hashchange', activate);
    fold();
    activate();
    const code = document.getElementById('codice-simulato');
    if (code) {
        const value = window.prompt('Codice di conferma simulato: ' + code.textContent + '\nInseriscilo per confermare la cancellazione.');
        if (value !== null) document.getElementById('codice').value = value;
    }
})();

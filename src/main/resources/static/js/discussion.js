const mentionsTemplate = document.querySelector('#discussion-mentions');
const mentions = mentionsTemplate
  ? Array.from(mentionsTemplate.content.querySelectorAll('span'), (item) => item.textContent)
  : [];

function attachMentionSuggestions(input, index) {
  const suggestions = document.createElement('div');
  suggestions.className = 'mention-suggestions';
  suggestions.id = `mention-suggestions-${index}`;
  suggestions.hidden = true;
  suggestions.setAttribute('role', 'group');
  suggestions.setAttribute('aria-label', 'Participant mentions');
  input.setAttribute('aria-controls', suggestions.id);
  input.after(suggestions);

  function closeSuggestions() {
    suggestions.hidden = true;
    suggestions.replaceChildren();
  }

  function updateSuggestions() {
    const position = input.selectionStart;
    const prefix = input.value.slice(0, position).match(/(?:^|\s)(@[a-z0-9_-]*)$/i)?.[1];
    if (!prefix || input.selectionEnd !== position) {
      closeSuggestions();
      return;
    }

    const matches = mentions.filter((mention) => mention.startsWith(prefix.toLowerCase())).slice(0, 6);
    if (matches.length === 0) {
      closeSuggestions();
      return;
    }

    const buttons = matches.map((mention) => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'button button-secondary';
      button.textContent = mention;
      button.addEventListener('click', () => {
        const suffix = input.value.slice(position).match(/^[a-z0-9_-]*/i)[0];
        input.setRangeText(`${mention} `, position - prefix.length, position + suffix.length, 'end');
        closeSuggestions();
        input.focus();
      });
      return button;
    });
    suggestions.replaceChildren(...buttons);
    suggestions.hidden = false;
  }

  input.addEventListener('input', updateSuggestions);
  input.addEventListener('keyup', (event) => {
    if (['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) updateSuggestions();
  });
  input.addEventListener('click', updateSuggestions);

  input.addEventListener('keydown', (event) => {
    if (suggestions.hidden) return;
    if (event.key === 'Escape') closeSuggestions();
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      suggestions.firstElementChild.focus();
    }
  });

  suggestions.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
      closeSuggestions();
      input.focus();
    }
  });

  const closeWhenLeaving = (event) => {
    if (event.relatedTarget !== input && !suggestions.contains(event.relatedTarget)) closeSuggestions();
  };
  input.addEventListener('focusout', closeWhenLeaving);
  suggestions.addEventListener('focusout', closeWhenLeaving);
}

if (mentions.length > 0) {
  document.querySelectorAll('[data-comment-input]').forEach(attachMentionSuggestions);
}

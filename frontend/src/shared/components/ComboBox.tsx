import { useEffect, useId, useRef, useState } from 'react';
import Icon from '@/shared/components/icons.tsx';

export interface ComboOption {
  value: string;
  label: string;
}

interface ComboBoxProps {
  value: string;
  onChange: (value: string) => void;
  options: ComboOption[];
  placeholder?: string;
  disabled?: boolean;
  // اگر false باشد، انتخاب همیشه باید یک مقدار داشته باشد و دکمه پاک‌کردن نیست.
  allowClear?: boolean;
  ariaLabel?: string;
}

// یکسان‌سازی ی/ک عربی با فارسی تا جست‌وجو سریع و بخشنده باشد.
function normalize(text: string): string {
  return text.replace(/ي/g, 'ی').replace(/ك/g, 'ک').trim();
}

// کمبوباکس قابل تایپ و جست‌وجو: تایپ کن، لیست فیلتر می‌شود، با کلیک یا Enter انتخاب کن.
export default function ComboBox({
  value,
  onChange,
  options,
  placeholder,
  disabled,
  allowClear = true,
  ariaLabel,
}: ComboBoxProps) {
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [highlighted, setHighlighted] = useState(-1);
  const rootRef = useRef<HTMLDivElement>(null);
  const listRef = useRef<HTMLUListElement>(null);
  const listId = useId();

  const selected = options.find((o) => o.value === value);
  const filtered = options.filter((o) =>
    normalize(o.label).includes(normalize(query)),
  );

  // بستن لیست با کلیک بیرون از کمبوباکس
  useEffect(() => {
    if (!open) return;
    function onDocMouseDown(event: MouseEvent) {
      if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
        close();
      }
    }
    document.addEventListener('mousedown', onDocMouseDown);
    return () => document.removeEventListener('mousedown', onDocMouseDown);
  }, [open ]);

  // گزینه هایلایت‌شده با کیبورد همیشه دیده شود.
  useEffect(() => {
    if (highlighted < 0) return;
    listRef.current
      ?.querySelector(`[data-index="${highlighted}"]`)
      ?.scrollIntoView({ block: 'nearest' });
  }, [highlighted]);

  function close() {
    setOpen(false);
    setQuery('');
    setHighlighted(-1);
  }

  function choose(option: ComboOption) {
    onChange(option.value);
    close();
  }

  function handleFocus() {
    if (disabled) return;
    setQuery('');
    setHighlighted(-1);
    setOpen(true);
  }

  function handleKeyDown(event: React.KeyboardEvent<HTMLInputElement>) {
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      if (!open) {
        setOpen(true);
        return;
      }
      setHighlighted((h) =>
        filtered.length === 0 ? -1 : (h + 1) % filtered.length,
      );
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      if (!open) {
        setOpen(true);
        return;
      }
      setHighlighted((h) =>
        filtered.length === 0 ? -1 : h <= 0 ? filtered.length - 1 : h - 1,
      );
    } else if (event.key === 'Enter') {
      if (open && highlighted >= 0 && filtered[highlighted]) {
        event.preventDefault();
        choose(filtered[highlighted]);
      } else if (open && filtered.length === 1) {
        event.preventDefault();
        choose(filtered[0]);
      }
    } else if (event.key === 'Escape') {
      event.preventDefault();
      close();
    }
  }

  return (
    <div className="combobox" ref={rootRef}>
      <input
        type="text"
        className="combobox-input"
        value={open ? query : (selected?.label ?? '')}
        placeholder={placeholder}
        disabled={disabled}
        autoComplete="off"
        role="combobox"
        aria-expanded={open}
        aria-controls={listId}
        aria-label={ariaLabel}
        aria-activedescendant={
          open && highlighted >= 0 ? `${listId}-option-${highlighted}` : undefined
        }
        onFocus={handleFocus}
        onChange={(e) => {
          setQuery(e.target.value);
          setHighlighted(-1);
          setOpen(true);
        }}
        onKeyDown={handleKeyDown}
      />
      {allowClear && value !== '' && !disabled && (
        <button
          type="button"
          className="combobox-clear"
          aria-label="پاک کردن انتخاب"
          onMouseDown={(e) => {
            e.preventDefault();
            onChange('');
            setQuery('');
            setHighlighted(-1);
          }}
        >
          ×
        </button>
      )}
      <span className="combobox-chevron" aria-hidden="true">
        <Icon name="chevron" />
      </span>
      {open && !disabled && (
        <ul className="combobox-list" id={listId} role="listbox" ref={listRef}>
          {filtered.length === 0 && (
            <li className="combobox-empty">موردی یافت نشد.</li>
          )}
          {filtered.map((option, index) => (
            <li
              key={option.value}
              id={`${listId}-option-${index}`}
              data-index={index}
              role="option"
              aria-selected={option.value === value}
              className={`combobox-option${index === highlighted ? ' highlighted' : ''}${option.value === value ? ' selected' : ''}`}
              onMouseDown={(e) => {
                e.preventDefault();
                choose(option);
              }}
              onMouseEnter={() => setHighlighted(index)}
            >
              {option.label}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

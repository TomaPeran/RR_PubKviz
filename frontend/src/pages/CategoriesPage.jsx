import { useEffect, useState } from 'react'
import { getCategories, createCategory, renameCategory, deleteCategory, getMyQuizzes, ApiError } from '../api.js'
import { isQuizEditable } from '../quiz.js'
import { Link } from '../router.jsx'
import Field from '../components/Field.jsx'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import CategoryQuestions from '../components/CategoryQuestions.jsx'

const formError = (err, fallback) =>
  err instanceof ApiError && err.fieldErrors.form ? err.fieldErrors.form : fallback

const nameError = (err, fallback) =>
  err instanceof ApiError ? err.fieldErrors.name ?? err.fieldErrors.form ?? fallback : fallback

const questionsLabel = (n) => (n % 10 === 1 && n % 100 !== 11 ? `${n} pitanje` : `${n} pitanja`)

// Stranica samo za Organizatora: kategorije pitanja (T-16). Kategorije su zajedničke svim organizatorima.
export default function CategoriesPage() {
  const [categories, setCategories] = useState(null)
  const [loadError, setLoadError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [renamingId, setRenamingId] = useState(null)

  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState(null)

  // Kvizovi u koje se pitanje iz kategorije može dodati ("Dodaj u svoj kviz").
  const [copyTargets, setCopyTargets] = useState([])

  const reload = () =>
    getCategories().then((list) => { setCategories(list); setLoadError(null) })

  useEffect(() => {
    reload().catch(() => setLoadError('Kategorije trenutno nisu dostupne.'))
    getMyQuizzes().then((list) => setCopyTargets(list.filter(isQuizEditable))).catch(() => setCopyTargets([]))
  }, [])

  function onCreated(category) {
    setNotice(`Kategorija „${category.name}“ je dodana.`)
    reload().catch(() => setCategories((list) => [...(list ?? []), category]))
  }

  function onRenamed(category) {
    setRenamingId(null)
    setNotice(`Kategorija je preimenovana u „${category.name}“.`)
    reload().catch(() => setCategories((list) => list.map((c) => (c.id === category.id ? category : c))))
  }

  function openDelete(category) {
    setNotice(null)
    setDeleteError(null)
    setDeleteTarget(category)
  }

  async function confirmDelete() {
    setDeleting(true)
    setDeleteError(null)
    try {
      await deleteCategory(deleteTarget.id)
      setCategories((list) => list.filter((c) => c.id !== deleteTarget.id))
      setNotice(`Kategorija „${deleteTarget.name}“ je obrisana.`)
      setDeleteTarget(null)
    } catch (err) {
      setDeleteError(formError(err, 'Brisanje trenutno nije moguće. Pokušaj ponovno.'))
    } finally {
      setDeleting(false)
    }
  }

  return (
    <section className="categories">
      <div className="page__head">
        <h1>Kategorije pitanja</h1>
        <Link to="/organizer" className="link">← Moji kvizovi</Link>
      </div>
      <p className="panel__note">Kategorije su zajedničke svim organizatorima. Svako pitanje mora imati kategoriju.</p>

      <div role="status">{notice && <p className="auth__success">{notice}</p>}</div>

      <NewCategoryForm onCreated={onCreated} onStart={() => setNotice(null)} />

      {loadError && <p className="panel__error">{loadError}</p>}
      {categories && categories.length === 0 && <p className="panel__note">Još nema nijedne kategorije.</p>}
      {categories && categories.length > 0 && (
        <ul className="category-list">
          {categories.map((c) => (
            <li key={c.id} className="category-row">
              {renamingId === c.id ? (
                <RenameForm category={c} onRenamed={onRenamed} onCancel={() => setRenamingId(null)} />
              ) : (
                <>
                  <span>
                    <strong>{c.name}</strong>{' '}
                    <span className="category-row__count">{questionsLabel(c.questionCount)}</span>
                  </span>
                  <span className="category-row__actions">
                    <button type="button" className="btn btn--small btn--ghost"
                            onClick={() => { setNotice(null); setRenamingId(c.id) }}>
                      Preimenuj
                    </button>
                    <button type="button" className="btn btn--small btn--outline-danger"
                            onClick={() => openDelete(c)} aria-label={`Obriši kategoriju ${c.name}`}>
                      Obriši
                    </button>
                  </span>
                </>
              )}
              <CategoryQuestions category={c} targets={copyTargets} onCopied={() => reload().catch(() => {})} />
            </li>
          ))}
        </ul>
      )}

      {deleteTarget && (
        <ConfirmDialog title="Obrisati kategoriju?" confirmLabel="Da, obriši" cancelLabel="Ne, zadrži"
                       busyLabel="Brišem…" delaySeconds={2} busy={deleting} error={deleteError}
                       onConfirm={confirmDelete} onCancel={() => setDeleteTarget(null)}>
          <p>Obrisati kategoriju <strong>{deleteTarget.name}</strong>?</p>
          {deleteTarget.questionCount > 0 && (
            <p>Koristi je {questionsLabel(deleteTarget.questionCount)}, pa se neće moći obrisati dok im ne promijeniš kategoriju.</p>
          )}
        </ConfirmDialog>
      )}
    </section>
  )
}

function NewCategoryForm({ onCreated, onStart }) {
  const [name, setName] = useState('')
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e) {
    e.preventDefault()
    onStart()
    if (!name.trim()) {
      setError('Naziv kategorije je obavezan')
      return
    }
    setSubmitting(true)
    try {
      onCreated(await createCategory(name))
      setName('')
      setError(null)
    } catch (err) {
      setError(nameError(err, 'Kategoriju trenutno nije moguće spremiti. Pokušaj ponovno.'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="profile__card" onSubmit={onSubmit} noValidate aria-labelledby="new-category">
      <h2 id="new-category">Nova kategorija</h2>
      <div className="team-inline">
        <Field name="category-name" label="Naziv kategorije" maxLength={100} autoComplete="off"
               placeholder="npr. Znanost" value={name} error={error}
               onChange={(e) => { setName(e.target.value); setError(null) }} />
        <button type="submit" className="btn" disabled={submitting}>
          {submitting ? 'Spremam…' : 'Dodaj'}
        </button>
      </div>
    </form>
  )
}

function RenameForm({ category, onRenamed, onCancel }) {
  const [name, setName] = useState(category.name)
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e) {
    e.preventDefault()
    if (!name.trim()) {
      setError('Naziv kategorije je obavezan')
      return
    }
    setSubmitting(true)
    try {
      onRenamed(await renameCategory(category.id, name))
    } catch (err) {
      setError(nameError(err, 'Kategoriju trenutno nije moguće preimenovati.'))
      setSubmitting(false)
    }
  }

  return (
    <form className="team-inline category-row__rename" onSubmit={onSubmit} noValidate>
      <Field name={`rename-${category.id}`} label={`Novi naziv za „${category.name}“`} maxLength={100}
             autoComplete="off" autoFocus value={name} error={error}
             onChange={(e) => { setName(e.target.value); setError(null) }} />
      <button type="submit" className="btn btn--small" disabled={submitting}>
        {submitting ? 'Spremam…' : 'Spremi'}
      </button>
      <button type="button" className="btn btn--small btn--ghost" onClick={onCancel} disabled={submitting}>
        Odustani
      </button>
    </form>
  )
}

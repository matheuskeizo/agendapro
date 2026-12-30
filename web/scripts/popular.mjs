// Cria um salão fictício, usando só a API. Uso: npm run demo
const API = process.env.API_URL ?? 'http://localhost:8081'
const SENHA = 'demonstracao-123'
const EMPRESA = process.env.EMPRESA ?? 'studio-aurora'

async function chamar(metodo, caminho, corpo, token) {
  const resposta = await fetch(API + caminho, {
    method: metodo,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: corpo && JSON.stringify(corpo),
  })
  const dados = await resposta.json().catch(() => null)
  if (!resposta.ok) {
    if (dados?.codigo === 'CODIGO_DE_EMPRESA_EM_USO') {
      console.error(`O salão "${EMPRESA}" já existe neste banco. Nada foi alterado. Para criar outro: EMPRESA=studio-demo npm run demo`)
      process.exit(1)
    }
    throw new Error(`${metodo} ${caminho}: ${resposta.status} ${dados?.detail ?? ''}`)
  }
  return dados
}

const entrar = async (email) => (await chamar('POST', '/auth/login', { codigoEmpresa: EMPRESA, email, senha: SENHA })).token

await chamar('POST', '/empresas', {
  nomeEmpresa: 'Studio Aurora', codigo: EMPRESA, fusoHorario: 'America/Sao_Paulo',
  nomeAdmin: 'Ana Souza', email: 'ana@email.com', senha: SENHA,
})
const admin = await entrar('ana@email.com')

const servicos = {}
for (const [nome, duracaoMinutos, preco] of [
  ['Corte', 45, 80], ['Escova', 45, 60], ['Coloração', 120, 220], ['Manicure', 45, 45], ['Sobrancelha', 30, 40],
]) {
  servicos[nome] = (await chamar('POST', '/servicos', { nome, duracaoMinutos, preco }, admin)).id
}

await chamar('POST', '/usuarios', { nome: 'Dani Rocha', email: 'dani@email.com', senha: SENHA, papel: 'RECEPCAO' }, admin)
const bia = await chamar('POST', '/usuarios', { nome: 'Bia Lima', email: 'bia@email.com', senha: SENHA, papel: 'PROFISSIONAL' }, admin)

const equipe = []
for (const [nome, usuarioId, faz] of [
  ['Bia Lima', bia.id, ['Corte', 'Escova', 'Coloração']],
  ['Caio Reis', null, ['Corte', 'Escova']],
  ['Eva Martins', null, ['Manicure', 'Sobrancelha']],
  ['Lia Campos', null, ['Coloração', 'Escova', 'Sobrancelha']],
]) {
  const { id } = await chamar('POST', '/profissionais', { nome, usuarioId }, admin)
  await chamar('PUT', `/profissionais/${id}/servicos`, { servicoIds: faz.map((s) => servicos[s]) }, admin)
  for (let dia = 1; dia <= 6; dia++) {
    await chamar('POST', `/profissionais/${id}/horarios`, { diaDaSemana: dia, horaInicio: '09:00', horaFim: '12:00' }, admin)
    await chamar('POST', `/profissionais/${id}/horarios`, { diaDaSemana: dia, horaInicio: '13:00', horaFim: '18:00' }, admin)
  }
  equipe.push({ id, faz })
}

const clientes = []
for (const [i, nome] of ['Maria Oliveira', 'Paula Nunes', 'Rita Moraes', 'Tiago Alves', 'Clara Pinto', 'Sofia Ramos',
  'Marina Costa', 'Bruno Teles'].entries()) {
  clientes.push((await chamar('POST', '/clientes', { nome, telefone: `1190000000${i}` }, admin)).id)
}
clientes.push((await chamar('POST', '/auth/cadastro', {
  codigoEmpresa: EMPRESA, nome: 'Joana Dias', telefone: '11900000009', email: 'joana@email.com', senha: SENHA,
})).id)

// de hoje até daqui a 6 dias, pegando horários que a própria API diz que estão livres
const hoje = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Sao_Paulo' }).format(new Date())
let vez = 0
for (let d = 0; d < 7; d++) {
  const data = new Date(`${hoje}T00:00:00Z`)
  data.setUTCDate(data.getUTCDate() + d)
  const dia = data.toISOString().slice(0, 10)
  if (data.getUTCDay() === 0) continue
  if (d > 0) {
    await chamar('POST', `/profissionais/${equipe[d % 4].id}/bloqueios`,
      { inicio: `${dia}T15:30:00-03:00`, fim: `${dia}T17:00:00-03:00`, motivo: 'Curso' }, admin)
  }
  for (const { id, faz } of equipe) {
    for (let n = 0; n < 4; n++) {
      const servicoId = servicos[faz[(n + d) % faz.length]]
      const { inicios } = await chamar('GET', `/profissionais/${id}/horarios-livres?servicoId=${servicoId}&dia=${dia}`, null, admin)
      if (inicios.length === 0) break
      const inicio = inicios[Math.floor((inicios.length * ((vez * 7) % 10)) / 12)]
      await chamar('POST', '/agendamentos', { profissionalId: id, servicoId, clienteId: clientes[vez % clientes.length], inicio }, admin)
      vez++
    }
  }
}

console.log(`Pronto: ${vez} horários marcados no Studio Aurora.

Código da empresa: ${EMPRESA}    Senha de todos: ${SENHA}
  Administração  ana@email.com
  Recepção       dani@email.com
  Profissional   bia@email.com
  Cliente        joana@email.com`)

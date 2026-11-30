import { getJson } from '../../../services/apiClient'

/**
 * @typedef {import('../contracts.types').ContractsPageResponseDto} ContractsPageResponseDto
 * @typedef {import('../contracts.types').ContractDetailResponseDto} ContractDetailResponseDto
 * @typedef {import('../contracts.types').PropertyDto} PropertyDto
 */

/**
 * @param {{
 *   search?: string,
 *   status?: string,
 *   propertyId?: string,
 *   termLength?: string,
 *   page?: number,
 *   size?: number,
 *   signal?: AbortSignal
 * }} options
 * @returns {Promise<ContractsPageResponseDto>}
 */
export function fetchContractsPage({
  search,
  status = 'ALL',
  propertyId,
  termLength = 'ALL',
  page = 0,
  size = 10,
  signal,
} = {}) {
  const params = new URLSearchParams({
    status,
    termLength,
    page: String(page),
    size: String(size),
  })
  if (search?.trim()) params.set('search', search.trim())
  if (propertyId) params.set('propertyId', propertyId)

  return getJson(`/api/contracts?${params.toString()}`, { signal })
}

/**
 * @param {number} id
 * @param {{signal?: AbortSignal}} options
 * @returns {Promise<ContractDetailResponseDto>}
 */
export function fetchContractDetail(id, { signal } = {}) {
  return getJson(`/api/contracts/${id}`, { signal })
}

/**
 * @param {{signal?: AbortSignal}} options
 * @returns {Promise<PropertyDto[]>}
 */
export async function fetchProperties({ signal } = {}) {
  const properties = await getJson('/api/properties', { signal, allowArray: true })
  if (!Array.isArray(properties)) {
    throw new Error('The properties service returned an invalid response.')
  }
  return properties
}
